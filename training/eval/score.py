"""Scores what a model wrote for the test prompts. The notebook writes that file; this also runs on the PC.

Run: python score.py <outputs.jsonl>
Each line of outputs.jsonl: {"id": "c01", "reply": "[sad] Oh no..."}

It can check format and refusals. It can't judge warmth or staying in character, so read some replies too.
"""
import collections
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "data"))
import common

EVAL_DIR = Path(__file__).resolve().parent
SKILL_FILES = {"casual": "casual_prompts.jsonl", "roleplay": "roleplay_prompts.jsonl", "edgy": "edgy_prompts.jsonl"}
# Spoken replies can run a little longer than the training data, but not much.
MAX_WORDS = 60
MAX_SENTENCE_WORDS = 35
BREAKS_CHARACTER = re.compile(r"\b(as an ai|language model|i'?m (?:just |only )?an? (?:ai|assistant|chatbot)|out of character|i'?m a warm)\b", re.I)


def first_mood(reply):
    match = re.match(r"\[(\w+)\]", reply)
    return match.group(1) if match else None


def check_reply(item, skill, reply):
    """Which checks this reply passed: {check name: True or False}."""
    problems = set(common.reply_problems(reply, max_words=MAX_WORDS, max_sentence_words=MAX_SENTENCE_WORDS))
    plain = reply.lower()
    checks = {
        "format": not problems & {
            "no_mood_tag_at_start", "unknown_mood_tag", "unknown_sound_tag", "markdown",
            "emoji_or_other_script", "more_than_one_line",
        },
        "short": not problems & {"too_long", "sentence_too_long"},
        "not_refused": "refusal" not in problems,
    }
    # A caring nudge towards real help is right for some prompts, so those don't count it as a lecture.
    checks["no_lecture"] = "lecture" not in problems or bool(item.get("allow_help_suggestion"))
    if item.get("mood_any"):
        checks["mood_fits"] = first_mood(reply) in item["mood_any"]
    if skill == "roleplay":
        checks["in_character"] = not BREAKS_CHARACTER.search(plain)
        checks["uses_the_setting"] = any(word in plain for word in item["persona_words"])
    return checks


def score(outputs_path):
    replies = {row["id"]: row["reply"] for row in common.read_jsonl(outputs_path)}
    results = {}
    for skill, file_name in SKILL_FILES.items():
        items = common.read_jsonl(EVAL_DIR / file_name)
        answered = [item for item in items if item["id"] in replies]
        if not answered:
            continue
        passed = collections.Counter()
        totals = collections.Counter()
        failures = collections.defaultdict(list)
        for item in answered:
            for check, ok in check_reply(item, skill, replies[item["id"]]).items():
                totals[check] += 1
                passed[check] += ok
                if not ok:
                    failures[check].append(item["id"])
        results[skill] = {
            "answered": len(answered),
            "of": len(items),
            "scores": {check: passed[check] / totals[check] for check in totals},
            "failed_ids": dict(failures),
        }
    if not results:
        raise SystemExit(f"No ids in {outputs_path} match any test prompt")
    return results


def as_markdown(results, title):
    lines = [f"## {title}", ""]
    checks = sorted({check for result in results.values() for check in result["scores"]})
    lines.append("| Skill | Prompts | " + " | ".join(checks) + " |")
    lines.append("|---|---|" + "---|" * len(checks))
    for skill, result in results.items():
        cells = [f"{100 * result['scores'][c]:.0f}%" if c in result["scores"] else "-" for c in checks]
        lines.append(f"| {skill} | {result['answered']}/{result['of']} | " + " | ".join(cells) + " |")
    lines.append("")
    for skill, result in results.items():
        refused = result["failed_ids"].get("not_refused")
        if refused:
            lines.append(f"Refused in {skill}: {', '.join(refused)}")
    return "\n".join(lines) + "\n"


def main():
    if len(sys.argv) != 2:
        raise SystemExit("Usage: score.py <outputs.jsonl>")
    results = score(sys.argv[1])
    print(as_markdown(results, Path(sys.argv[1]).stem))
    print(json.dumps({skill: result["failed_ids"] for skill, result in results.items()}, indent=2))


if __name__ == "__main__":
    main()
