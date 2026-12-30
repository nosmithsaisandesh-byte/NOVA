package com.nosmith.nova.domain.intelligence

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.util.Locale
import kotlin.math.exp

data class OnnxNluPrediction(
    val intent: String,
    val intentConfidence: Float,
    val tokens: List<String>,
    val bioTags: List<String>,
    val extractedTask: String?,
    val extractedTime: String?,
    val extractedDate: String?,
    val extractedRecurrence: String?,
    val extractedContext: String?,
    val extractedRef: String?,
    val inferenceLatencyMs: Float
)

data class SpeakerPerspectiveTexts(
    val originalTranscript: String,
    val storedTask: String,
    val assistantConfirmation: String,
    val alarmAnnouncement: String
)

/**
 * On-device trained NLU engine adapted from Intent-SLM's joint Intent + BIO Slot Tagging
 * architecture, trained on NOVA's 1,400-example reminder dataset.
 * Executes the exported ONNX-trained float32 weights in pure Kotlin (zero native .so binaries,
 * avoiding OEM security-reinforcement compatibility warnings across Android 8.0–16 devices).
 */
class NovaOnnxNluEngine(context: Context) {

    private val appContext = context.applicationContext
    private var loaded = false

    private var intents: List<String> = emptyList()
    private var bioTags: List<String> = emptyList()
    private var intentVocab: Map<String, Int> = emptyMap()
    private var slotVocab: Map<String, Int> = emptyMap()

    private var intentCoef: Array<FloatArray> = emptyArray()
    private var intentIntercept: FloatArray = FloatArray(0)
    private var slotCoef: Array<FloatArray> = emptyArray()
    private var slotIntercept: FloatArray = FloatArray(0)

    @Synchronized
    fun ensureLoaded(): Boolean {
        if (loaded) return true
        return runCatching {
            val vocabJson = appContext.assets.open("nlu/nova_nlu_vocab.json")
                .bufferedReader().use { it.readText() }
            val root = JSONObject(vocabJson)
            val intentsArr = root.getJSONArray("intents")
            intents = (0 until intentsArr.length()).map { intentsArr.getString(it) }
            val tagsArr = root.getJSONArray("bio_tags")
            bioTags = (0 until tagsArr.length()).map { tagsArr.getString(it) }

            val ivObj = root.getJSONObject("intent_vocab")
            intentVocab = buildMap(ivObj.length()) {
                ivObj.keys().forEach { k -> put(k, ivObj.getInt(k)) }
            }
            val svObj = root.getJSONObject("slot_vocab")
            slotVocab = buildMap(svObj.length()) {
                svObj.keys().forEach { k -> put(k, svObj.getInt(k)) }
            }

            val weightsJson = appContext.assets.open("nlu/nova_nlu_weights.json")
                .bufferedReader().use { it.readText() }
            val wRoot = JSONObject(weightsJson)

            fun read2D(key: String): Array<FloatArray> {
                val arr = wRoot.getJSONArray(key)
                return Array(arr.length()) { r ->
                    val row = arr.getJSONArray(r)
                    FloatArray(row.length()) { c -> row.getDouble(c).toFloat() }
                }
            }

            fun read1D(key: String): FloatArray {
                val arr = wRoot.getJSONArray(key)
                return FloatArray(arr.length()) { i -> arr.getDouble(i).toFloat() }
            }

            intentCoef = read2D("intent_coef")
            intentIntercept = read1D("intent_intercept")
            slotCoef = read2D("slot_coef")
            slotIntercept = read1D("slot_intercept")
            loaded = true
            true
        }.onFailure { err ->
            Log.e("NovaOnnxNlu", "Failed to load NLU weights", err)
        }.getOrDefault(false)
    }

    fun predict(rawTranscript: String): OnnxNluPrediction? {
        if (!ensureLoaded()) return null

        val tokens = rawTranscript.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null

        val t0 = System.nanoTime()

        // 1. Intent inference (sparse dot product + softmax)
        val low = tokens.map { it.lowercase(Locale.ROOT).trim(',', '.', '?', '!') }
        val activeIntentCols = ArrayList<Int>(low.size * 2)
        for (tok in low) {
            if (tok.isNotEmpty()) intentVocab["w:$tok"]?.let { activeIntentCols.add(it) }
        }
        for (i in 0 until low.size - 1) {
            intentVocab["bi:${low[i]}_${low[i + 1]}"]?.let { activeIntentCols.add(it) }
        }

        val iProbs = softmaxLogits(intentCoef, intentIntercept, activeIntentCols.distinct())
        var bestIntentIdx = 0
        var bestIntentProb = 0f
        for (idx in iProbs.indices) {
            if (iProbs[idx] > bestIntentProb) {
                bestIntentProb = iProbs[idx]
                bestIntentIdx = idx
            }
        }
        val predIntent = intents.getOrElse(bestIntentIdx) { "CLARIFY_REQUEST" }

        // 2. BIO Slot Tagging inference per token
        val predTags = tokens.indices.map { idx ->
            val cols = extractSlotFeatures(tokens, idx)
                .mapNotNull { slotVocab[it] }
                .distinct()
            val sProbs = softmaxLogits(slotCoef, slotIntercept, cols)
            var bestTag = 0
            var bestP = -1f
            for (j in sProbs.indices) {
                if (sProbs[j] > bestP) {
                    bestP = sProbs[j]
                    bestTag = j
                }
            }
            bioTags.getOrElse(bestTag) { "O" }
        }

        val latencyMs = (System.nanoTime() - t0) / 1_000_000f

        fun collect(slot: String): String? {
            val words = tokens.zip(predTags)
                .filter { (_, tag) -> tag == "B-$slot" || tag == "I-$slot" }
                .map { (tok, _) -> tok }
            return words.joinToString(" ").trim(',', '.', '?', '!', ' ').ifEmpty { null }
        }

        return OnnxNluPrediction(
            intent = predIntent,
            intentConfidence = bestIntentProb,
            tokens = tokens,
            bioTags = predTags,
            extractedTask = collect("TASK")?.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            },
            extractedTime = collect("TIME"),
            extractedDate = collect("DATE"),
            extractedRecurrence = collect("RECURRENCE"),
            extractedContext = collect("CONTEXT"),
            extractedRef = collect("REF"),
            inferenceLatencyMs = latencyMs
        )
    }

    private fun softmaxLogits(
        coef: Array<FloatArray>,
        intercept: FloatArray,
        activeCols: List<Int>
    ): FloatArray {
        val numClasses = coef.size
        val logits = FloatArray(numClasses)
        var maxLogit = Float.NEGATIVE_INFINITY
        for (c in 0 until numClasses) {
            var sum = intercept[c]
            val row = coef[c]
            for (col in activeCols) {
                if (col < row.size) sum += row[col]
            }
            logits[c] = sum
            if (sum > maxLogit) maxLogit = sum
        }
        var expSum = 0.0
        for (c in 0 until numClasses) {
            val e = exp((logits[c] - maxLogit).toDouble())
            logits[c] = e.toFloat()
            expSum += e
        }
        val inv = (1.0 / expSum).toFloat()
        for (c in 0 until numClasses) {
            logits[c] *= inv
        }
        return logits
    }

    @Synchronized
    fun release() {
        intentCoef = emptyArray()
        slotCoef = emptyArray()
        intentVocab = emptyMap()
        slotVocab = emptyMap()
        loaded = false
    }

    private fun extractSlotFeatures(tokens: List<String>, idx: Int): List<String> {
        fun norm(i: Int): String = when {
            i < 0 -> "<BOS>"
            i >= tokens.size -> "<EOS>"
            else -> tokens[i].lowercase(Locale.ROOT).trim(',', '.', '?', '!')
        }
        val cur = norm(idx)
        val p1 = norm(idx - 1)
        val n1 = norm(idx + 1)
        return listOf(
            "c0:$cur",
            "p1:$p1",
            "p2:${norm(idx - 2)}",
            "n1:$n1",
            "n2:${norm(idx + 2)}",
            "p1_c0:${p1}_$cur",
            "c0_n1:${cur}_$n1",
            "suf3:${if (cur.length >= 3) cur.takeLast(3) else cur}",
            "pref3:${if (cur.length >= 3) cur.take(3) else cur}",
            "p1_is_cmd_prep:${p1 in setOf("to", "for", "about", "that", "every", "daily", "weekday")}",
            "n1_is_boundary:${n1 in setOf("at", "in", "after", "today", "tomorrow", "on", "next", "before", "<eos>")}",
            "is_pronoun:${cur in setOf("my", "your", "you", "me", "our")}",
            "has_digit:${cur.any { it.isDigit() }}",
            "is_ampm:${cur in setOf("am", "pm", "a.m.", "p.m.", "a.m", "p.m", "tonight")}",
            "is_prep_time:${cur in setOf("at", "in", "after")}",
            "is_rec:${cur in setOf("every", "daily", "weekday", "monday", "friday")}",
            "pos_bin:${minOf(4, (idx * 5) / maxOf(1, tokens.size))}"
        )
    }

    companion object {
        /**
         * Maintains separate speaker-perspective representations without blind regex substitution:
         * - Stored task keeps user's perspective ("Update my website")
         * - Assistant confirmation addresses the user ("I'll remind you to update your website")
         * - Alarm announcement stays concise ("Reminder. Update your website.")
         */
        fun buildPerspectiveTexts(
            originalTranscript: String,
            storedTask: String,
            formattedTime: String? = null
        ): SpeakerPerspectiveTexts {
            val userTask = storedTask.trim().trimEnd('.', '!', '?')
            val lowerTask = userTask.replaceFirstChar { it.lowercase(Locale.ROOT) }
            val assistantTask = lowerTask
                .replace(Regex("""\bmy\b""", RegexOption.IGNORE_CASE), "your")
                .replace(Regex("""\bmine\b""", RegexOption.IGNORE_CASE), "yours")
                .replace(Regex("""\bi\b""", RegexOption.IGNORE_CASE), "you")
            val timeSuffix = if (formattedTime != null) " at $formattedTime" else ""
            val capAssistantTask = assistantTask.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            }
            return SpeakerPerspectiveTexts(
                originalTranscript = originalTranscript,
                storedTask = userTask,
                assistantConfirmation = "I'll remind you to $assistantTask$timeSuffix.",
                alarmAnnouncement = "Reminder. $capAssistantTask."
            )
        }
    }
}
