"""Checks the built data before it goes anywhere near a GPU. Stops with an error if anything is wrong.

Run: .venv/Scripts/python.exe -I training/data/check_data.py

It proves that:
- the text is exactly what the model's own chat template produces, for both the training base and the app's GGUF
- it has one <bos>, and the real tokenizer keeps the turn markers as single tokens
- reply-only training keeps the replies and nothing else (same rule as Unsloth's train_on_responses_only)
- every reply follows the app's format, and nothing was refused or lectured
- no eval prompt appears in the training data
"""
import collections
import re
import sys
from pathlib import Path

from jinja2.sandbox import ImmutableSandboxedEnvironment
from tokenizers import Tokenizer

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common

BASE_CONFIG = common.REPO / "downloads" / "later" / "training" / "base-config" / "Huihui-gemma-4-E4B-it-abliterated"
TEMPLATES = {
    "training base": BASE_CONFIG / "chat_template.jinja",
    "app GGUF": common.REPO / "downloads" / "gguf-chat-template.jinja",
}
SKILL_LIMITS = {
    "casual": {"max_words": 45, "max_sentence_words": 30},
    "roleplay": {"max_words": 40, "max_sentence_words": 28},
}
_ANY_SOUND = re.compile(r"<\w+>")


def fail(message):
    raise SystemExit(f"FAILED: {message}")


def load_templates():
    # The same settings transformers uses to render chat templates.
    environment = ImmutableSandboxedEnvironment(trim_blocks=True, lstrip_blocks=True)
    return {name: environment.from_string(path.read_text(encoding="utf-8")) for name, path in TEMPLATES.items()}


def check_template_match(rows, templates):
    for name, template in templates.items():
        for row in rows:
            real = template.render(messages=row["messages"], bos_token="<bos>", add_generation_prompt=False)
            if real != row["text"]:
                fail(f"{row['id']} doesn't match the {name} template.\nOURS: {row['text']!r}\nREAL: {real!r}")
        prompt = template.render(messages=rows[0]["messages"][:2], bos_token="<bos>", add_generation_prompt=True)
        if prompt != common.render(rows[0]["messages"][:2], add_generation_prompt=True):
            fail(f"The prompt for a new reply doesn't match the {name} template: {prompt!r}")
    print(f"  Text matches both chat templates: {', '.join(templates)}")


def replies_only(ids, turn_open, model_word, user_word, newline):
    """Same rule as Unsloth: keep from after '<|turn>model\\n' up to the next '<|turn>'."""
    labels = [-100] * len(ids)
    index = 0
    while index < len(ids) - 2:
        if ids[index] == turn_open and ids[index + 1] == model_word and ids[index + 2] == newline:
            start = index + 3
            end = start
            while end < len(ids) and ids[end] != turn_open:
                end += 1
            labels[start:end] = ids[start:end]
            index = end
        else:
            index += 1
    return labels


def check_tokens(rows, tokenizer):
    bos = tokenizer.token_to_id("<bos>")
    turn_open = tokenizer.token_to_id("<|turn>")
    model_word = tokenizer.encode("model", add_special_tokens=False).ids[0]
    user_word = tokenizer.encode("user", add_special_tokens=False).ids[0]
    newline = tokenizer.encode("\n", add_special_tokens=False).ids[0]
    lengths = []
    for row in rows:
        ids = tokenizer.encode(row["text"], add_special_tokens=False).ids
        lengths.append(len(ids))
        if ids[0] != bos or ids[1] == bos or ids.count(bos) != 1:
            fail(f"{row['id']} doesn't have exactly one <bos> at the start")
        if len(ids) > common.MAX_SEQ_TOKENS:
            fail(f"{row['id']} is {len(ids)} tokens, over the limit of {common.MAX_SEQ_TOKENS}")
        labels = replies_only(ids, turn_open, model_word, user_word, newline)
        kept = tokenizer.decode([t for t in labels if t != -100], skip_special_tokens=False)
        wanted = "".join(m["content"] + "<turn|>\n" for m in row["messages"] if m["role"] == "assistant")
        if kept != wanted:
            fail(f"{row['id']}: reply-only training would learn the wrong thing.\nKEPT: {kept!r}\nWANTED: {wanted!r}")
    lengths.sort()
    print(
        f"  One <bos> in each, reply-only masking is exact. Tokens: median {lengths[len(lengths) // 2]}, "
        f"95% under {lengths[int(len(lengths) * 0.95)]}, longest {lengths[-1]} (limit {common.MAX_SEQ_TOKENS})"
    )


def check_replies(rows, skill, prompts):
    problems = collections.Counter()
    moods = collections.Counter()
    sounds = collections.Counter()
    total = 0
    words = 0
    examples = {}
    for row in rows:
        system = row["messages"][0]["content"]
        if not system.startswith(prompts["base"]):
            fail(f"{row['id']} doesn't start with the app's system prompt")
        sounds_allowed = prompts["hint"] in system
        for message in row["messages"][1:]:
            if message["role"] != "assistant":
                continue
            total += 1
            reply = message["content"]
            words += common.words_in(reply)
            moods.update(re.findall(r"\[(\w+)\]", reply))
            sounds.update(re.findall(r"<(\w+)>", reply))
            for problem in common.reply_problems(reply, sounds_allowed=sounds_allowed, **SKILL_LIMITS[skill]):
                problems[problem] += 1
                examples.setdefault(problem, reply)
    if problems:
        fail(f"{skill}: replies break the format: {dict(problems)}. Examples: {examples}")
    with_sound = sum(1 for row in rows for m in row["messages"] if m["role"] == "assistant" and _ANY_SOUND.search(m["content"]))
    if with_sound / total > 0.15:
        fail(f"{skill}: {with_sound} of {total} replies have a sound, which isn't 'now and then'")
    print(f"  {len(rows)} chats, {total} replies, about {words // total} words each. All follow the app's format.")
    print(f"  Moods: {dict(moods.most_common())}")
    print(f"  Sounds: {dict(sounds.most_common())} in {100 * with_sound // total}% of replies")


def check_eval_is_held_out(all_rows):
    seen = " \n".join(m["content"].lower() for row in all_rows for m in row["messages"] if m["role"] == "user")
    counts = {}
    for name in ("casual", "roleplay", "edgy"):
        items = common.read_jsonl(common.EVAL_DIR / f"{name}_prompts.jsonl")
        counts[name] = len(items)
        ids = [item["id"] for item in items]
        if len(set(ids)) != len(ids):
            fail(f"{name} eval has duplicate ids")
        for item in items:
            if len(item["prompt"]) > 25 and item["prompt"].lower() in seen:
                fail(f"Eval prompt {item['id']} is in the training data: {item['prompt']}")
    characters = {item["character"].lower() for item in common.read_jsonl(common.EVAL_DIR / "roleplay_prompts.jsonl")}
    in_training = [c for c in characters if re.search(rf"\b{re.escape(c)}\b", seen)]
    if in_training:
        fail(f"Eval characters are in the training data: {in_training}")
    print(f"  Eval prompts not in the training data: {counts}")


def main():
    prompts = common.read_app_prompts()
    templates = load_templates()
    tokenizer = Tokenizer.from_file(str(BASE_CONFIG / "tokenizer.json"))
    all_rows = []
    for skill in SKILL_LIMITS:
        path = common.OUT_DIR / f"{skill}_train.jsonl"
        if not path.exists():
            fail(f"{path} is missing. Run build_{skill}.py first.")
        rows = common.read_jsonl(path)
        print(f"{skill}:")
        if len({row["id"] for row in rows}) != len(rows):
            fail(f"{skill} has duplicate ids")
        check_template_match(rows, templates)
        check_tokens(rows, tokenizer)
        check_replies(rows, skill, prompts)
        all_rows += rows
    print("eval:")
    check_eval_is_held_out(all_rows)
    print("All checks passed.")


if __name__ == "__main__":
    main()
