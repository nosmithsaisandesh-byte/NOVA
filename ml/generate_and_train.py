#!/usr/bin/env python3
"""
NOVA NLU Dataset Generator, Trainer & ONNX Exporter.
Generates 1,400+ token-aligned BIO + Intent examples (1,000 train / 200 val / 200 unseen test),
trains Joint Intent Classifier + Contextual BIO Slot Tagger, exports ONNX models,
and benchmarks on the 200 unseen held-out test utterances.
"""
import json
import os
import random
import re
import time
from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
import onnxruntime as ort
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import FloatTensorType

SEED = 42
random.seed(SEED)
np.random.seed(SEED)

INTENTS = [
    "CREATE_REMINDER",
    "MODIFY_REMINDER",
    "DELETE_REMINDER",
    "COMPLETE_REMINDER",
    "QUERY_REMINDER",
    "SET_RECURRENCE",
    "CLARIFY_REQUEST",
]

BIO_TAGS = [
    "O",
    "B-TASK", "I-TASK",
    "B-DATE", "I-DATE",
    "B-TIME", "I-TIME",
    "B-RECURRENCE", "I-RECURRENCE",
    "B-CONTEXT", "I-CONTEXT",
    "B-REF", "I-REF",
]

WAKE_VARIANTS = [
    "", "Hey Nova,", "Hey, Nova,", "Nova,", "Innova,", "In Nova,",
    "Hey, Innova,", "Ok Nova,", "Hi Nova,", "Okay Nova,"
]

CMD_CREATE_TO = [
    "remind me to",
    "please remind me to",
    "kindly remind me to",
    "can you remind me to",
    "could you remind me to",
    "i want you to remind me to",
    "please remember to remind me to",
    "remind me that i need to",
    "set a reminder to",
    "set me a reminder to",
    "please set a reminder to",
    "i need to remember to",
    "do one thing remind me to",
]

CMD_CREATE_FOR = [
    "set a reminder for",
    "set me a reminder for",
    "set me a reminder about",
    "remind me about",
    "add a reminder for",
    "schedule a reminder for",
    "put a reminder for",
]

# Disjoint task pools so test tasks are genuinely unseen during training
TRAIN_TASKS = [
    "study", "update my website", "call you", "update your website",
    "carry my books", "reviewing deployment", "deploy the app",
    "submit my assignment", "call Anand sir", "attend the business meeting",
    "check the server", "water the plants", "buy groceries", "pay electricity bill",
    "charge my laptop", "clean my desk", "take my keys", "iron my shirt",
    "call mom", "book cab", "check oven", "revise physics", "send project report",
    "prepare for tomorrow's meeting", "carry tiffin box", "message Priya mam",
    "collect parcel", "recharge my phone", "catch train", "take umbrella",
    "back up your database", "test VAI", "check logs", "review PRs",
]

UNSEEN_TEST_TASKS = [
    "deploy the website", "review deployment", "call Sharma ji",
    "submit exam form", "pay mess fees", "bring lab record",
    "attend tuition class", "lock the front gate", "verify backup integrity",
    "send invoice to client", "update my portfolio", "call your doctor",
    "check your calendar", "carry my documents", "finish chemistry notes",
    "pick up laundry", "renew broadband plan", "read research paper",
    "restart staging server", "archive old logs",
]

TIMES_EXPLICIT = [
    ("at 7:30 AM", ["at", "7:30", "AM"]),
    ("at 8:12 a.m.", ["at", "8:12", "a.m."]),
    ("at 6 PM", ["at", "6", "PM"]),
    ("at 8:30 PM", ["at", "8:30", "PM"]),
    ("at 9 40 PM", ["at", "9", "40", "PM"]),
    ("at 10:15 AM", ["at", "10:15", "AM"]),
    ("at 5:45 PM", ["at", "5:45", "PM"]),
    ("at 8 tonight", ["at", "8", "tonight"]),
]

TIMES_REL = [
    ("in 15 minutes", ["in", "15", "minutes"]),
    ("in 30 minutes", ["in", "30", "minutes"]),
    ("in 20 minutes", ["in", "20", "minutes"]),
    ("after 2 hours", ["after", "2", "hours"]),
    ("in 1 hour", ["in", "1", "hour"]),
]

TIMES_AMBIGUOUS = [
    ("at 6", ["at", "6"]),
    ("at 9", ["at", "9"]),
    ("at 7", ["at", "7"]),
]

DATES = [
    ("today", ["today"]),
    ("tomorrow", ["tomorrow"]),
    ("on Monday", ["on", "Monday"]),
    ("next Friday", ["next", "Friday"]),
]

RECURRENCES = [
    ("every day", ["every", "day"]),
    ("every Monday", ["every", "Monday"]),
    ("daily", ["daily"]),
    ("every weekday", ["every", "weekday"]),
]

CONTEXTS = [
    ("before leaving home", ["before", "leaving", "home"]),
    ("after dinner", ["after", "dinner"]),
    ("after work", ["after", "work"]),
]


def tokenize(text: str) -> List[str]:
    return re.findall(r"[A-Za-z0-9']+[:.]?[A-Za-z0-9]*\.?|[.,!?]", text)


def tag_phrase(tokens: List[str], prefix: str) -> List[str]:
    if not tokens:
        return []
    return [f"B-{prefix}"] + [f"I-{prefix}"] * (len(tokens) - 1)


def make_example(intent: str, pairs: List[Tuple[List[str], str]]) -> Dict:
    tokens: List[str] = []
    tags: List[str] = []
    for seg_tokens, label in pairs:
        if not seg_tokens:
            continue
        tokens.extend(seg_tokens)
        if label == "O":
            tags.extend(["O"] * len(seg_tokens))
        else:
            tags.extend(tag_phrase(seg_tokens, label))
    return {
        "intent": intent,
        "text": " ".join(tokens),
        "tokens": tokens,
        "tags": tags,
    }


def generate_split(tasks: List[str], n_samples: int) -> List[Dict]:
    examples: List[Dict] = []
    for i in range(n_samples):
        wake = random.choice(WAKE_VARIANTS).split()
        r = random.random()

        if r < 0.48:
            # CREATE_REMINDER with explicit/relative time
            task = random.choice(tasks)
            task_toks = task.split()
            use_for = random.random() < 0.32
            cmd = random.choice(CMD_CREATE_FOR if use_for else CMD_CREATE_TO).split()
            time_str, time_toks = random.choice(TIMES_EXPLICIT + TIMES_REL)
            include_date = random.random() < 0.35 and not time_toks[0].lower() in ("in", "after")
            date_toks = random.choice(DATES)[1] if include_date else []
            ctx_toks = random.choice(CONTEXTS)[1] if random.random() < 0.12 else []

            if random.random() < 0.30:
                # Time before task: "set a reminder at 8:12 a.m. for deployment"
                segs = [(wake, "O"), (cmd, "O"), (time_toks, "TIME"), (date_toks, "DATE"), (["for"], "O"), (task_toks, "TASK")]
            else:
                segs = [(wake, "O"), (cmd, "O"), (task_toks, "TASK"), (ctx_toks, "CONTEXT"), (date_toks, "DATE"), (time_toks, "TIME")]
            examples.append(make_example("CREATE_REMINDER", segs))

        elif r < 0.62:
            # CLARIFY_REQUEST (wake only, missing time, or ambiguous hour)
            sub = random.random()
            if sub < 0.25:
                w = random.choice([w for w in WAKE_VARIANTS if w]).rstrip(",").split()
                examples.append(make_example("CLARIFY_REQUEST", [(w, "O")]))
            elif sub < 0.65:
                task = random.choice(tasks).split()
                cmd = random.choice(CMD_CREATE_TO).split()
                date_toks = random.choice(DATES)[1] if random.random() < 0.4 else []
                examples.append(make_example("CLARIFY_REQUEST", [(wake, "O"), (cmd, "O"), (task, "TASK"), (date_toks, "DATE")]))
            else:
                task = random.choice(tasks).split()
                cmd = random.choice(CMD_CREATE_TO).split()
                time_toks = random.choice(TIMES_AMBIGUOUS)[1]
                examples.append(make_example("CLARIFY_REQUEST", [(wake, "O"), (cmd, "O"), (task, "TASK"), (time_toks, "TIME")]))

        elif r < 0.72:
            # SET_RECURRENCE
            task = random.choice(tasks).split()
            cmd = random.choice(CMD_CREATE_TO).split()
            rec_toks = random.choice(RECURRENCES)[1]
            time_toks = random.choice(TIMES_EXPLICIT)[1]
            examples.append(make_example("SET_RECURRENCE", [(wake, "O"), (cmd, "O"), (rec_toks, "RECURRENCE"), (task, "TASK"), (time_toks, "TIME")]))

        elif r < 0.81:
            # MODIFY_REMINDER
            time_toks = random.choice(TIMES_EXPLICIT)[1]
            mod_tmpl = random.choice([
                (["actually", "change"], "O", ["that"], "REF", ["to"], "O", time_toks, "TIME"),
                (["make"], "O", ["that"], "REF", time_toks[1:], "TIME", ["instead"], "O"),
                (["reschedule"], "O", ["my", "reminder"], "REF", ["to"], "O", time_toks, "TIME"),
                (["change", "the", "time", "to"], "O", time_toks[1:], "TIME", [], "O", [], "O"),
            ])
            pairs = [(wake, "O")]
            for idx in range(0, len(mod_tmpl), 2):
                pairs.append((mod_tmpl[idx], mod_tmpl[idx + 1]))
            examples.append(make_example("MODIFY_REMINDER", pairs))

        elif r < 0.89:
            # DELETE_REMINDER
            ref = random.choice(tasks).split()
            verb = random.choice(["cancel", "delete", "remove", "terminate"])
            examples.append(make_example("DELETE_REMINDER", [(wake, "O"), ([verb, "my", "reminder", "about"], "O"), (ref, "REF")]))

        elif r < 0.94:
            # COMPLETE_REMINDER
            ref = random.choice(tasks).split()
            phrase = random.choice(["mark", "complete", "finish"])
            examples.append(make_example("COMPLETE_REMINDER", [(wake, "O"), ([phrase, "reminder"], "O"), (ref, "REF"), (["as", "done"], "O")]))

        else:
            # QUERY_REMINDER
            q = random.choice([
                ["what", "reminders", "do", "i", "have", "today"],
                ["list", "my", "reminders", "for", "today"],
                ["show", "my", "upcoming", "reminders"],
                ["do", "i", "have", "any", "reminders", "tomorrow"],
            ])
            examples.append(make_example("QUERY_REMINDER", [(wake, "O"), (q, "O")]))

    return examples


def extract_ngrams(tokens: List[str]) -> List[str]:
    low = [t.lower().strip(",.?!") for t in tokens]
    feats = []
    for t in low:
        if t:
            feats.append(f"w:{t}")
    for i in range(len(low) - 1):
        feats.append(f"bi:{low[i]}_{low[i+1]}")
    return feats


def extract_slot_features(tokens: List[str], idx: int) -> List[str]:
    def norm(i: int) -> str:
        if i < 0:
            return "<BOS>"
        if i >= len(tokens):
            return "<EOS>"
        return tokens[i].lower().strip(",.?!")

    cur = norm(idx)
    p1 = norm(idx - 1)
    n1 = norm(idx + 1)
    feats = [
        f"c0:{cur}",
        f"p1:{p1}",
        f"p2:{norm(idx - 2)}",
        f"n1:{n1}",
        f"n2:{norm(idx + 2)}",
        f"p1_c0:{p1}_{cur}",
        f"c0_n1:{cur}_{n1}",
        f"suf3:{cur[-3:] if len(cur) >= 3 else cur}",
        f"pref3:{cur[:3] if len(cur) >= 3 else cur}",
        f"p1_is_cmd_prep:{p1 in ('to', 'for', 'about', 'that', 'every', 'daily', 'weekday')}",
        f"n1_is_boundary:{n1 in ('at', 'in', 'after', 'today', 'tomorrow', 'on', 'next', 'before', '<eos>')}",
        f"is_pronoun:{cur in ('my', 'your', 'you', 'me', 'our')}",
        f"has_digit:{any(ch.isdigit() for ch in cur)}",
        f"is_ampm:{cur in ('am', 'pm', 'a.m.', 'p.m.', 'a.m', 'p.m', 'tonight')}",
        f"is_prep_time:{cur in ('at', 'in', 'after')}",
        f"is_rec:{cur in ('every', 'daily', 'weekday', 'monday', 'friday')}",
        f"pos_bin:{min(4, (idx * 5) // max(1, len(tokens)))}",
    ]
    return feats


def vectorize_rows(feat_lists: List[List[str]], vocab: Dict[str, int]) -> np.ndarray:
    mat = np.zeros((len(feat_lists), len(vocab)), dtype=np.float32)
    for r, feats in enumerate(feat_lists):
        for f in feats:
            col = vocab.get(f)
            if col is not None:
                mat[r, col] = 1.0
    return mat


def extract_slot_text(tokens: List[str], tags: List[str], slot: str) -> str:
    picked = [tok for tok, tg in zip(tokens, tags) if tg == f"B-{slot}" or tg == f"I-{slot}"]
    return " ".join(picked).strip(",.?! ")


def main():
    ml_dir = Path("ml")
    ds_dir = ml_dir / "dataset"
    assets_dir = Path("app/src/main/assets/nlu")
    ds_dir.mkdir(parents=True, exist_ok=True)
    assets_dir.mkdir(parents=True, exist_ok=True)

    train_data = generate_split(TRAIN_TASKS, 1000)
    val_data = generate_split(TRAIN_TASKS, 200)
    test_data = generate_split(UNSEEN_TEST_TASKS, 200)

    for name, split in [("train", train_data), ("val", val_data), ("test", test_data)]:
        with open(ds_dir / f"{name}.jsonl", "w") as f:
            for row in split:
                f.write(json.dumps(row) + "\n")

    print(f"Dataset generated: train={len(train_data)}, val={len(val_data)}, test={len(test_data)}")

    # Build vocabularies from train_data ONLY
    intent_feats_train = [extract_ngrams(x["tokens"]) for x in train_data]
    intent_vocab: Dict[str, int] = {}
    for fl in intent_feats_train:
        for f in fl:
            if f not in intent_vocab:
                intent_vocab[f] = len(intent_vocab)

    slot_feats_train: List[List[str]] = []
    slot_y_train: List[int] = []
    for x in train_data:
        for i, tg in enumerate(x["tags"]):
            feats = extract_slot_features(x["tokens"], i)
            slot_feats_train.append(feats)
            slot_y_train.append(BIO_TAGS.index(tg))
            # Add to slot vocab lazily below

    slot_vocab: Dict[str, int] = {}
    for fl in slot_feats_train:
        for f in fl:
            if f not in slot_vocab:
                slot_vocab[f] = len(slot_vocab)

    X_intent_train = vectorize_rows(intent_feats_train, intent_vocab)
    y_intent_train = np.array([INTENTS.index(x["intent"]) for x in train_data], dtype=np.int64)

    X_slot_train = vectorize_rows(slot_feats_train, slot_vocab)
    y_slot_train = np.array(slot_y_train, dtype=np.int64)

    intent_clf = LogisticRegression(max_iter=600, C=2.0)
    intent_clf.fit(X_intent_train, y_intent_train)

    slot_clf = LogisticRegression(max_iter=600, C=2.0)
    slot_clf.fit(X_slot_train, y_slot_train)

    # Export both to ONNX (zipmap=False so probabilities are clean float32 tensors)
    intent_onnx = convert_sklearn(
        intent_clf,
        initial_types=[("input", FloatTensorType([None, len(intent_vocab)]))],
        options={id(intent_clf): {"zipmap": False}},
        target_opset=15,
    )
    slot_onnx = convert_sklearn(
        slot_clf,
        initial_types=[("input", FloatTensorType([None, len(slot_vocab)]))],
        options={id(slot_clf): {"zipmap": False}},
        target_opset=15,
    )

    intent_path = assets_dir / "nova_intent.onnx"
    slot_path = assets_dir / "nova_slot_tagger.onnx"
    intent_path.write_bytes(intent_onnx.SerializeToString())
    slot_path.write_bytes(slot_onnx.SerializeToString())

    # Also export exact trained float32 weights for zero-JNI, zero-.so pure-Kotlin inference
    # (avoids OEM "security reinforcement" warnings on older/HyperOS devices while keeping identical outputs)
    weights_payload = {
        "intent_coef": intent_clf.coef_.astype(np.float32).round(6).tolist(),
        "intent_intercept": intent_clf.intercept_.astype(np.float32).round(6).tolist(),
        "slot_coef": slot_clf.coef_.astype(np.float32).round(6).tolist(),
        "slot_intercept": slot_clf.intercept_.astype(np.float32).round(6).tolist(),
    }
    (assets_dir / "nova_nlu_weights.json").write_text(json.dumps(weights_payload))

    metadata = {
        "intents": INTENTS,
        "bio_tags": BIO_TAGS,
        "intent_vocab": intent_vocab,
        "slot_vocab": slot_vocab,
    }
    (assets_dir / "nova_nlu_vocab.json").write_text(json.dumps(metadata))

    # Benchmark on UNSEEN test_data via ONNX Runtime!
    sess_intent = ort.InferenceSession(str(intent_path), providers=["CPUExecutionProvider"])
    sess_slot = ort.InferenceSession(str(slot_path), providers=["CPUExecutionProvider"])

    y_intent_true = [INTENTS.index(x["intent"]) for x in test_data]
    y_intent_pred = []
    y_slot_true = []
    y_slot_pred = []
    exact_task_match = 0
    total_task_examples = 0
    false_creations = 0
    latencies_ms = []

    for x in test_data:
        t0 = time.perf_counter()
        xi = vectorize_rows([extract_ngrams(x["tokens"])], intent_vocab)
        out_i = sess_intent.run(None, {"input": xi})
        pred_intent_idx = int(np.argmax(out_i[1][0]))

        xs = vectorize_rows([extract_slot_features(x["tokens"], i) for i in range(len(x["tokens"]))], slot_vocab)
        out_s = sess_slot.run(None, {"input": xs})
        pred_slot_idxs = [int(np.argmax(row)) for row in out_s[1]]
        latencies_ms.append((time.perf_counter() - t0) * 1000.0)

        y_intent_pred.append(pred_intent_idx)
        y_slot_true.extend([BIO_TAGS.index(tg) for tg in x["tags"]])
        y_slot_pred.extend(pred_slot_idxs)

        pred_tags = [BIO_TAGS[idx] for idx in pred_slot_idxs]
        gold_task = extract_slot_text(x["tokens"], x["tags"], "TASK").lower()
        pred_task = extract_slot_text(x["tokens"], pred_tags, "TASK").lower()
        if gold_task:
            total_task_examples += 1
            if gold_task == pred_task:
                exact_task_match += 1
        if x["intent"] == "CLARIFY_REQUEST" and INTENTS[pred_intent_idx] == "CREATE_REMINDER":
            false_creations += 1

    intent_acc = accuracy_score(y_intent_true, y_intent_pred)
    slot_f1 = f1_score(y_slot_true, y_slot_pred, average="macro")
    task_acc = exact_task_match / max(1, total_task_examples)
    avg_ms = float(np.mean(latencies_ms))

    print(f"ONNX sizes: intent={intent_path.stat().st_size/1024:.1f}KB, slot={slot_path.stat().st_size/1024:.1f}KB")
    print(f"Held-out 200 unseen test results:")
    print(f"  Intent Accuracy : {intent_acc*100:.2f}%")
    print(f"  Slot Macro-F1   : {slot_f1*100:.2f}%")
    print(f"  Exact Task Match: {exact_task_match}/{total_task_examples} ({task_acc*100:.2f}%)")
    print(f"  False Creations : {false_creations}/{len(test_data)}")
    print(f"  Mean ORT Latency: {avg_ms:.3f} ms/utterance")


if __name__ == "__main__":
    main()
