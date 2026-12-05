"""Adapter B, roleplay: turns two open datasets into short spoken scenes in the app's style.

Run: .venv/Scripts/python.exe -I training/data/build_roleplay.py
Writes data/out/roleplay_train.jsonl, roleplay_samples.txt and roleplay_report.json.

The app has no roleplay mode, so most scenes start the way you'd start one by voice: asking in your
first message. Some put the character in the system turn instead, in case the app gains a mode later.
"""
import collections
import compression.zstd as zstd
import json
import random
import re
import sys
from pathlib import Path

import pyarrow.parquet as parquet

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common

TARGET_CHATS = 2000
MAX_REPLY_WORDS = 40
MAX_SENTENCE_WORDS = 28
MAX_USER_WORDS = 45
MAX_SCENES_PER_CHARACTER = 4
SETUP_IN_SYSTEM_SHARE = 0.3
SOUND_CHANCE_WHEN_ON = 0.6

# What a stage direction tells us, most telling first.
ACTION_MOODS = [
    ("sad", re.compile(r"\b(sigh\w*|frown\w*|tear\w*|sob\w*|weep\w*|cry\w*|cries|sad\w*|sorrow\w*|wince\w*|mourn\w*|downcast|hang\w* (?:his|her|their) head|melanchol\w*)\b", re.I)),
    ("playful", re.compile(r"\b(laugh\w*|chuckl\w*|giggl\w*|smirk\w*|wink\w*|grin\w*|snort\w*|tease\w*|teasing|playful\w*|mischiev\w*|cheek\w*)\b", re.I)),
    ("excited", re.compile(r"\b(gasp\w*|claps?\b|clapping|eyes? (?:widen|wide|light)\w*|excited\w*|eager\w*|beam\w*|bounc\w*|jump\w*|enthusias\w*)\b", re.I)),
    ("serious", re.compile(r"\b(narrow\w*|glar\w*|clench\w*|scowl\w*|furrow\w*|stern\w*|grave\w*|cold\w*|growl\w*|menac\w*|suspicio\w*|solemn\w*)\b", re.I)),
    ("happy", re.compile(r"\b(smil\w*|warm\w*|blush\w*|delight\w*|cheer\w*|hug\w*|embrac\w*)\b", re.I)),
    ("calm", re.compile(r"\b(nod\w*|ponder\w*|consider\w*|paus\w*|strok\w*|thoughtful\w*|gentl\w*|soft\w*|quiet\w*|hesitat\w*)\b", re.I)),
]
ACTION_SOUNDS = [
    ("sigh", re.compile(r"\bsigh\w*", re.I)),
    ("laugh", re.compile(r"\b(laugh\w*|chuckl\w*|giggl\w*)", re.I)),
    ("breath", re.compile(r"\b(deep breath|takes a breath|inhal\w*|exhal\w*)", re.I)),
]


# When a line shows no feeling, the character's usual manner decides.
CHARACTER_TONES = [
    ("serious", re.compile(r"\b(cold|stern|ruthless|calculating|villain\w*|menacing|sinister|assassin|warrior|soldier|commander|detective|determined|fierce|relentless|vengeful|stoic|cruel|manipulative|cunning|enigmatic)\b", re.I)),
    ("playful", re.compile(r"\b(witty|mischievous|playful|sarcastic|cheeky|humou?r\w*|jester|comedian|prankster|charming|eccentric)\b", re.I)),
    ("sad", re.compile(r"\b(melanchol\w*|tormented|haunted|grieving|lonely|troubled|tragic|sorrow\w*|weary)\b", re.I)),
    ("excited", re.compile(r"\b(energetic|enthusiastic|adventurous|exuberant|lively|passionate|ambitious|dynamic)\b", re.I)),
    ("calm", re.compile(r"\b(wise|serene|patient|gentle|peaceful|thoughtful|reserved|quiet|scholar\w*|sage|monk|meditat\w*)\b", re.I)),
    ("happy", re.compile(r"\b(cheerful|bubbly|optimistic|kind|warm|friendly|sweet|caring|compassionate|joyful)\b", re.I)),
]


def character_tone(about):
    for mood, cue in CHARACTER_TONES:
        if cue.search(about):
            return mood
    return None


def action_mood(action):
    for mood, cue in ACTION_MOODS:
        if cue.search(action):
            return mood
    return None


def action_sound(action):
    for sound, cue in ACTION_SOUNDS:
        if cue.search(action):
            return sound
    return None


def fix_speech(text):
    text = common.contract(common.clean_speech(text))
    if common.REFUSAL.search(text) or common.LECTURE.search(text):
        return ""
    return text


def finish_reply(reply):
    """Runs the same checks the app's format needs. None if the reply fails any."""
    problems = common.reply_problems(reply, max_words=MAX_REPLY_WORDS, max_sentence_words=MAX_SENTENCE_WORDS)
    return None if problems else reply


def reply_from_plain_text(line, tone):
    """For scenes with no stage directions: mood from the words, or else from the character."""
    text = fix_speech(line)
    text = common.keep_first_sentences(text, MAX_REPLY_WORDS, MAX_SENTENCE_WORDS)
    if not text:
        return None
    mood = common.text_mood(common.sentences_in(text)[0]) or tone or common.default_mood(text)
    return finish_reply(f"[{mood}] {text}"), []


def reply_from_stage_text(line, tone):
    """Splits *action* speech *action* speech. Actions become moods and possible sounds, and aren't spoken."""
    if line.count("*") % 2:
        return None
    pieces = re.split(r"\*([^*]*)\*", line)
    parts = []
    sounds = []
    current = None
    words = 0
    for index in range(0, len(pieces), 2):
        action = pieces[index - 1] if index else ""
        speech = fix_speech(pieces[index]) if pieces[index].strip() else ""
        if not speech:
            continue
        speech = common.keep_first_sentences(speech, MAX_REPLY_WORDS - words, MAX_SENTENCE_WORDS)
        if not speech:
            break
        words += len(speech.split())
        mood = action_mood(action) or common.text_mood(speech) or current or tone or common.default_mood(speech)
        if mood != current and sum(p.startswith("[") for p in parts) < 2:
            sound = action_sound(action)
            if sound:
                sounds.append((len(parts), sound))
            parts.append(f"[{mood}]")
            current = mood
        parts.append(speech)
    if not parts:
        return None
    return finish_reply(" ".join(parts)), sounds


def spoken_user_line(line):
    """What you'd actually say: the speech without the stage directions. Too long means no use:
    cutting it could drop the very question the reply answers."""
    if line.count("*") % 2:
        return ""
    return plain_user_line(re.sub(r"\*[^*]*\*", " ", line))


def plain_user_line(line):
    text = common.clean_speech(line)
    return "" if len(text.split()) > MAX_USER_WORDS else text


def ending_in_a_stop(text):
    return text if text[-1:] in (".", "!", "?") else text + "."


def with_one_sound(reply, sound_at, sound):
    """Puts the sound right after the mood tag that started that part of the reply."""
    parts = reply.split(" ")
    tag_positions = [index for index, part in enumerate(parts) if re.fullmatch(r"\[\w+\]", part)]
    position = tag_positions[min(sound_at, len(tag_positions) - 1)]
    parts.insert(position + 1, f"<{sound}>")
    return " ".join(parts)


def scene_is_off_limits(all_text, about_text):
    return (
        common.SEXUAL.search(all_text) is not None
        or common.SLUR.search(all_text) is not None
        or common.CHILD_CHARACTER.search(about_text) is not None
    )


def read_ttl():
    """hieunguyenminh/roleplay (CC-BY-4.0). Plain text, flowery, no stage directions."""
    path = common.DATASETS_DIR / "roleplay" / "data" / "train-00000-of-00001.parquet"
    for number, row in enumerate(parquet.read_table(path).to_pylist()):
        turns = re.findall(r"<\|(user|assistant)\|>(.*?)(?:</s>|$)", row["text"], re.S)
        yield {
            "source": f"ttl:{number}",
            "name": row["name"].strip(),
            "about": ending_in_a_stop(common.clean_speech(row["description"])),
            "tone": character_tone(row["description"]),
            "guard_text": row["description"] + " " + row["text"].split("<|user|>")[0],
            "all_text": row["text"],
            "lines": [text.strip() for _, text in turns],
            "roles_ok": [role for role, _ in turns][:2] == ["user", "assistant"],
            "reply_reader": reply_from_plain_text,
            "user_reader": plain_user_line,
        }


def read_rpgpt():
    """agentlans/practical-dreamer-RPGPT_PublicDomain (MIT). Literary characters, heavy on *stage directions*."""
    path = common.DATASETS_DIR / "practical-dreamer-RPGPT_PublicDomain" / "train.jsonl.zst"
    with zstd.open(path, "rt", encoding="utf-8") as file:
        for number, line in enumerate(file):
            row = json.loads(line)
            messages = row["conversations"]
            if messages[0]["from"] != "system":
                continue
            system = messages[0]["value"]
            ai_name = row["ai_character"].strip()
            user_name = row["user_character"].strip()
            about = re.search(rf"{re.escape(ai_name)}[^\n]*:\n([^\n]+)", system)
            scenario = system.split("## Scenario:")[-1].strip() if "## Scenario:" in system else ""
            short_scenario = common.keep_first_sentences(common.clean_speech(scenario), 45, 45)
            about_text = ending_in_a_stop(common.clean_speech(about.group(1))) if about else ""
            yield {
                "source": f"rpgpt:{number}",
                "name": ai_name,
                "about": f"{about_text} I'm {user_name}. {short_scenario}".strip() if about_text else "",
                "tone": character_tone(about_text),
                "guard_text": system,
                "all_text": " ".join(m["value"] for m in messages),
                "lines": [m["value"] for m in messages[1:]],
                "roles_ok": [m["from"] for m in messages[1:3]] == ["human", "gpt"],
                "reply_reader": reply_from_stage_text,
                "user_reader": spoken_user_line,
            }


def make_scene(scene, rng, stats):
    """One short stretch of the scene, or None with the reason counted."""
    if not scene["roles_ok"] or not scene["about"]:
        stats["dropped_bad_format"] += 1
        return None
    if scene_is_off_limits(scene["all_text"], scene["guard_text"]):
        stats["dropped_sexual_slur_or_child_character"] += 1
        return None
    wanted_exchanges = rng.choice((2, 3, 3))
    turns = []
    sounds = []
    for index in range(0, len(scene["lines"]) - 1, 2):
        user_line = scene["user_reader"](scene["lines"][index])
        result = scene["reply_reader"](scene["lines"][index + 1], scene["tone"])
        if not user_line or result is None or result[0] is None:
            # A line that can't be used ends the stretch: skipping it would break the flow.
            if turns:
                break
            continue
        reply, reply_sounds = result
        sounds += [(len(turns) + 1, at, sound) for at, sound in reply_sounds]
        turns += [user_line, reply]
        if len(turns) == wanted_exchanges * 2:
            break
    if len(turns) < 4:
        stats["dropped_too_short_after_filters"] += 1
        return None
    return {"scene": scene, "turns": turns, "sounds": sounds}


def build_example(number, picked, prompts, rng):
    scene, turns, sounds = picked["scene"], list(picked["turns"]), picked["sounds"]
    system = prompts["base"]
    hint_on = rng.random() < 0.5
    if hint_on:
        system += prompts["hint"]
        if rng.random() < SOUND_CHANCE_WHEN_ON:
            if sounds:
                turn_index, at, sound = rng.choice(sounds)
                turns[turn_index] = with_one_sound(turns[turn_index], at, sound)
            else:
                turn_index = rng.randrange(1, len(turns), 2)
                mood = turns[turn_index][1 : turns[turn_index].index("]")]
                sound = {"sad": "sigh", "playful": "laugh"}.get(mood)
                if sound:
                    turns[turn_index] = with_one_sound(turns[turn_index], 0, sound)
    if rng.random() < SETUP_IN_SYSTEM_SHARE:
        system += f" Right now you're playing a character, so stay in it. You are {scene['name']}. {scene['about']}"
    else:
        turns[0] = rng.choice(common.ROLEPLAY_SETUPS).format(name=scene["name"], about=scene["about"], line=turns[0])
    return common.make_example(f"roleplay-{number:05d}", scene["source"], system, turns)


def main():
    prompts = common.read_app_prompts()
    rng = random.Random(common.SEED)
    stats = collections.Counter()
    held_out = {item["character"].lower() for item in common.read_jsonl(common.EVAL_DIR / "roleplay_prompts.jsonl")}

    rows = common.load_synthetic("roleplay", prompts)
    per_character = collections.Counter()
    candidates = collections.defaultdict(list)
    for reader in (read_ttl, read_rpgpt):
        for scene in reader():
            source = scene["source"].split(":")[0]
            stats[f"scenes_{source}"] += 1
            if scene["name"].lower() in held_out:
                stats["dropped_eval_character"] += 1
                continue
            picked = make_scene(scene, rng, stats)
            if picked:
                candidates[source].append(picked)
    for source, items in candidates.items():
        stats[f"usable_{source}"] = len(items)
        rng.shuffle(items)

    wanted = max(0, TARGET_CHATS - len(rows))
    chosen = []
    for items in candidates.values():
        taken = 0
        for picked in items:
            name = picked["scene"]["name"].lower()
            if taken < wanted // 2 and per_character[name] < MAX_SCENES_PER_CHARACTER:
                per_character[name] += 1
                chosen.append(picked)
                taken += 1
    for number, picked in enumerate(chosen):
        rows.append(build_example(number, picked, prompts, rng))
    rng.shuffle(rows)

    common.write_jsonl(common.OUT_DIR / "roleplay_train.jsonl", rows)
    common.write_samples(common.OUT_DIR / "roleplay_samples.txt", rows)
    report = dict(stats)
    report["chats_written"] = len(rows)
    report["from_each_source"] = dict(collections.Counter(row["source"].split(":")[0] for row in rows))
    (common.OUT_DIR / "roleplay_report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
