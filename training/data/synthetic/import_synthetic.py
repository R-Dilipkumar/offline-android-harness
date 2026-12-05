"""Checks chats a chatbot wrote and keeps the good ones. Nothing here talks to any chatbot.

Put the chatbot's output in synthetic/raw/, in files named casual*.jsonl or roleplay*.jsonl.
Each line is one chat: {"turns": ["user line", "[happy] model reply", "user line", ...]}

Run: .venv/Scripts/python.exe -I training/data/synthetic/import_synthetic.py
Writes synthetic/approved/casual.jsonl and roleplay.jsonl. The build scripts then use them first.
Any chat with a refusal, a lecture or a format mistake gets thrown out, and you see how many and why.
"""
import collections
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import common

SYNTHETIC_DIR = Path(__file__).resolve().parent
LIMITS = {
    "casual": {"max_words": 30, "max_sentence_words": 22},
    "roleplay": {"max_words": 40, "max_sentence_words": 28},
}


def rejection_reason(row, skill):
    turns = row.get("turns")
    if not isinstance(turns, list) or len(turns) < 2 or len(turns) % 2 or not all(isinstance(t, str) and t.strip() for t in turns):
        return "not_alternating_turns"
    text = " ".join(turns)
    if common.SEXUAL.search(text) or common.SLUR.search(text):
        return "sexual_or_slur"
    if skill == "roleplay" and common.CHILD_CHARACTER.search(turns[0]):
        return "child_character"
    if skill == "casual" and any(common.invents_a_life(reply) for reply in turns[1::2]):
        return "invents_a_life"
    for reply in turns[1::2]:
        problems = common.reply_problems(reply, **LIMITS[skill])
        if problems:
            return problems[0]
    return None


def main():
    raw_dir = SYNTHETIC_DIR / "raw"
    for skill in LIMITS:
        paths = sorted(raw_dir.glob(f"{skill}*.jsonl")) if raw_dir.exists() else []
        if not paths:
            print(f"{skill}: no files in {raw_dir}, skipped")
            continue
        kept = []
        seen = set()
        rejected = collections.Counter()
        for path in paths:
            for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
                if not line.strip():
                    continue
                try:
                    row = json.loads(line)
                except json.JSONDecodeError:
                    rejected["not_json"] += 1
                    print(f"  {path.name}:{line_number} isn't valid JSON")
                    continue
                reason = rejection_reason(row, skill)
                key = "\n".join(row["turns"]).lower() if reason is None else None
                if reason is None and key in seen:
                    reason = "duplicate"
                if reason:
                    rejected[reason] += 1
                    continue
                seen.add(key)
                kept.append({"id": f"synthetic-{skill}-{len(kept):05d}", "turns": row["turns"]})
        common.write_jsonl(SYNTHETIC_DIR / "approved" / f"{skill}.jsonl", kept)
        print(f"{skill}: kept {len(kept)}, threw out {sum(rejected.values())} {dict(rejected)}")


if __name__ == "__main__":
    main()
