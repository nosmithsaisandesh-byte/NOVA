package com.nosmith.nova.data.repository

import com.nosmith.nova.data.db.MemoryDao
import com.nosmith.nova.data.db.MemoryEntity
import kotlinx.coroutines.flow.Flow
import java.util.Locale

sealed interface MemoryLookupResult {
    data class Found(val memory: MemoryEntity) : MemoryLookupResult
    data class Ambiguous(val candidates: List<MemoryEntity>) : MemoryLookupResult
    data object NotFound : MemoryLookupResult
}

sealed interface MemorySaveResult {
    data class Saved(val memory: MemoryEntity) : MemorySaveResult
    data class Updated(val memory: MemoryEntity) : MemorySaveResult
}

/**
 * Local-only persistent memory store backed by Room.
 * Never expires memories automatically and never transmits data externally.
 */
class MemoryRepository(private val dao: MemoryDao) {

    fun observeAll(): Flow<List<MemoryEntity>> = dao.observeActive()

    fun observeArchived(): Flow<List<MemoryEntity>> = dao.observeArchived()

    suspend fun getAll(): List<MemoryEntity> = dao.getAll()

    suspend fun setArchived(id: Long, archived: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        dao.setArchived(id, archived, nowMillis)
    }

    suspend fun saveOrUpdate(
        subject: String,
        content: String,
        fullStatement: String,
        category: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): MemorySaveResult {
        val canonical = normalizeSubject(subject)
        val keywords = buildKeywords(canonical, content)
        val resolvedCategory = category?.takeIf { it.isNotBlank() } ?: inferCategory(canonical, content)
        val existingList = dao.findByExactSubject(canonical)
        val existing = existingList.firstOrNull()
        return if (existing != null) {
            val updated = existing.copy(
                subject = canonical,
                subjectDisplay = subject.trim(),
                content = content.trim(),
                fullStatement = fullStatement.trim(),
                keywords = keywords,
                category = resolvedCategory,
                isArchived = false,
                updatedAtMillis = nowMillis
            )
            dao.update(updated)
            MemorySaveResult.Updated(updated)
        } else {
            val entity = MemoryEntity(
                subject = canonical,
                subjectDisplay = subject.trim(),
                content = content.trim(),
                fullStatement = fullStatement.trim(),
                keywords = keywords,
                category = resolvedCategory,
                isArchived = false,
                createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis
            )
            val id = dao.insert(entity)
            MemorySaveResult.Saved(entity.copy(id = id))
        }
    }

    suspend fun updateById(
        id: Long,
        subject: String,
        content: String,
        fullStatement: String,
        category: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): MemoryEntity? {
        val existing = dao.getById(id) ?: return null
        val canonical = normalizeSubject(subject)
        val resolvedCategory = category?.takeIf { it.isNotBlank() } ?: existing.category
        val updated = existing.copy(
            subject = canonical,
            subjectDisplay = subject.trim(),
            content = content.trim(),
            fullStatement = fullStatement.trim(),
            keywords = buildKeywords(canonical, content),
            category = resolvedCategory,
            updatedAtMillis = nowMillis
        )
        dao.update(updated)
        return updated
    }

    suspend fun retrieve(query: String): MemoryLookupResult {
        val canonical = normalizeSubject(query)
        val exact = dao.findByExactSubject(canonical)
        if (exact.size == 1) return MemoryLookupResult.Found(exact.first())
        if (exact.size > 1) return MemoryLookupResult.Ambiguous(exact)

        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return MemoryLookupResult.NotFound
        val all = dao.getAll()
        val scored = all.mapNotNull { mem ->
            val memTokens = (tokenize(mem.subject) + mem.keywords.split(',')).toSet()
            val hits = queryTokens.count { qt ->
                memTokens.any { mt -> mt == qt || mt.contains(qt) || qt.contains(mt) }
            }
            if (hits > 0) mem to hits else null
        }.sortedByDescending { it.second }

        if (scored.isEmpty()) return MemoryLookupResult.NotFound
        val topScore = scored.first().second
        val topMatches = scored.filter { it.second == topScore }.map { it.first }
        return if (topMatches.size == 1) {
            MemoryLookupResult.Found(topMatches.first())
        } else {
            MemoryLookupResult.Ambiguous(topMatches)
        }
    }

    suspend fun deleteByQuery(query: String): MemoryEntity? {
        return when (val found = retrieve(query)) {
            is MemoryLookupResult.Found -> {
                dao.deleteById(found.memory.id)
                found.memory
            }
            else -> null
        }
    }

    suspend fun deleteById(id: Long): Boolean = dao.deleteById(id) > 0

    suspend fun deleteAll() {
        dao.deleteAll()
    }

    private fun normalizeSubject(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""^(?:my|the|a|an|old\s+location\s+of\s+(?:my|the)?)\s+"""), "")
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun buildKeywords(subject: String, content: String): String =
        (tokenize(subject) + tokenize(content)).distinct().joinToString(",")

    private fun tokenize(text: String): List<String> {
        val stop = setOf("my", "the", "is", "are", "in", "on", "at", "to", "of", "and", "a", "an", "where", "did", "i", "keep", "put", "store", "kept")
        return text.lowercase(Locale.ROOT)
            .split(Regex("""[^\p{L}\p{N}]+"""))
            .filter { it.length >= 2 && it !in stop }
            .flatMap { tok ->
                if (tok.length > 3 && tok.endsWith("s") && !tok.endsWith("ss")) listOf(tok, tok.dropLast(1))
                else listOf(tok)
            }
            .distinct()
    }

    fun inferCategory(subject: String, content: String): String {
        val combined = "$subject $content".lowercase(Locale.ROOT)
        return when {
            Regex("""\b(sock|shirt|pant|clothes|wardrobe|closet|wallet|key|keys|glass|watch|shoe|passport|bag|jacket)\b""").containsMatchIn(combined) -> "PERSONAL"
            Regex("""\b(book|notebook|notes|exam|study|homework|assignment|physics|math|pen|college|class)\b""").containsMatchIn(combined) -> "STUDY"
            Regex("""\b(document|laptop|badge|office|meeting|briefcase|file|report|contract|id|work)\b""").containsMatchIn(combined) -> "WORK"
            Regex("""\b(charger|cable|ssd|usb|phone|keyboard|mouse|router|wifi|password|pin|code|pc|mac|android|tech)\b""").containsMatchIn(combined) -> "TECH"
            Regex("""\b(room|shelf|rack|drawer|garage|car|bike|locker|kitchen|desk|table|home|house)\b""").containsMatchIn(combined) -> "PLACES"
            else -> "GENERAL"
        }
    }
}
