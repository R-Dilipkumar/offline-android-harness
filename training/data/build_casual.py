"""Adapter A, casual personality: turns Synthetic-Persona-Chat into short spoken chats in the app's style.

Run: .venv/Scripts/python.exe -I training/data/build_casual.py
Writes data/out/casual_train.jsonl, casual_samples.txt and casual_report.json.

The source lines are polite but a bit flat, so this only fixes the format and adds simple reactions.
Real warmth has to come from the synthetic set (see synthetic/README.md), which goes in first.
"""
import collections
import csv
import json
import random
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common

TARGET_CHATS = 1500
MAX_REPLY_WORDS = 30
MAX_SENTENCE_WORDS = 22
# No two opening words may take more than this share of the replies, or the model picks up a tic.
MAX_OPENER_SHARE = 0.025
SOUND_CHANCE_WHEN_ON = 0.6
MOOD_SHARE = {"happy": 0.24, "calm": 0.18, "excited": 0.16, "sad": 0.16, "playful": 0.14, "serious": 0.12}

# The test split stays out, so it can never leak into training.
SPC_FILES = ("Synthetic-Persona-Chat_train.csv", "New-Persona-New-Conversations.csv")

SAD_CONTEXT = re.compile(
    r"\b(died|passed away|lost my|cancer|divorc\w*|broke up|got fired|laid off|lonely|depress\w*|injur\w*|addict\w*"
    r"|i'?m (?:so |really |very )?(?:sad|stressed|anxious|scared|worried|exhausted)"
    r"|hospital|surgery|funeral|failed|homesick|miss(?:ing)? (?:my|him|her))\b",
    re.I,
)
CHEERFUL_OPENER = re.compile(r"^(that's (great|awesome|cool|nice|amazing|wonderful)|wow|awesome|great|cool|nice)\b", re.I)
REACTION_FIRST = re.compile(r"^\[\w+\] (?:<\w+> )?(oh|aw|wow|whoa|ooh|hmm|haha|yeah|mm|well|same)\b", re.I)
# Interview questions make a chat feel like a form, so too many of them sink a window.
INTERVIEW = re.compile(r"\b(what(?:'s| is) your favorite|what do you do|do you have any|what are your hobbies|what kind of)\b", re.I)

HARD_THINGS = "hard|tough|rough|awful|terrible|scary|stressful|difficult|horrible|frustrating|sad|painful|exhausting"
OPENER_REWRITES = [
    (rf"^That sounds (?:really |so |pretty |very )?({HARD_THINGS})\b", (r"Oh no... that sounds \1", r"Aw... that sounds \1", r"Oh man... that sounds \1")),
    (rf"^That(?:'s| is) (?:so |really )?(too bad|{HARD_THINGS})\b", (r"Oh no... that's \1", r"Aw... that's \1", r"Oh man... that's \1")),
    (r"^I'm (?:so |really |very )?sorry\b", ("Oh no... I'm so sorry", "Aw... I'm really sorry", "Oh... I'm so sorry")),
    (r"^Sorry to hear\b", ("Oh no... sorry to hear", "Aw... sorry to hear")),
    (r"^That's (awesome|amazing|incredible|so cool)\b", (r"Wow, that's \1", r"Oh wow, that's \1", r"Whoa, that's \1")),
    (r"^That's (great|wonderful|fantastic|nice|good)\b", (r"Oh that's \1", r"Aw that's \1", r"Oh nice, that's \1")),
    (r"^That's cool\b", ("Oh that's cool", "Ooh that's cool", "Oh cool")),
    (r"^That sounds\b", ("Oh that sounds", "Ooh that sounds", "Mm, that sounds")),
    (r"^Me too\b", ("Oh me too", "Same here", "Me too", "Me too", "Oh same", "Haha me too")),
    (r"^I love\b", ("Oh I love", "Ooh I love", "Aw I love", "I love", "I love")),
    (r"^I like\b", ("Oh I like", "Mm, I like", "I like", "I like")),
    (r"^You should\b", ("Oh you should", "Yeah you should", "You should")),
    (r"^Sounds good\b", ("Oh sounds good", "Mm, sounds good", "Sounds good")),
    (r"^Those are\b", ("Ooh those are", "Oh those are", "Those are")),
    (r"^No problem\b", ("Aw no problem", "Of course", "No problem")),
    (r"^So,? what\b", ("Hmm... so what", "So what", "Ooh so what")),
    (r"^(?:Exactly|Definitely|Absolutely)\b", ("Yeah exactly", "Oh exactly", "Yes, exactly")),
    (r"^I agree\b", ("Yeah, I agree", "Yeah, totally", "Mm, I agree")),
    (r"^I know\b", ("Yeah, I know", "Oh I know")),
    (r"^Yes\b", ("Yeah", "Yeah")),
    (r"^(?:Thanks|Thank you)\b", ("Aw, thanks", "Aw thank you", "Oh thanks")),
    (r"^I'm glad\b", ("Aw, I'm glad", "Oh I'm glad")),
    (r"^I'm sure\b", ("Oh I'm sure", "Oh I bet")),
    (r"^I'm not sure\b", ("Hmm... I'm not sure", "Hmm, I'm not sure...")),
    (r"^I don't know\b", ("Hmm... I don't know", "I don't know...")),
    (r"^I think\b", ("Hmm... I think", "I think", "I think", "Well... I think")),
    (r"^Well,\s*", ("Well... ", "Well... ")),
    (r"^Hmm+,?\s*", ("Hmm... ", "Hmm... ")),
    (r"^Really\?", ("Oh really?", "Wait, really?")),
    (r"^Congratulations\b", ("Wow, congratulations", "Oh wow, congratulations")),
    (r"^Oh, ", ("Oh ", "Oh ")),
    (r"^lol\b", ("Haha", "Haha")),
]


def rewrite_opener(text, rng):
    for pattern, options in OPENER_REWRITES:
        if re.search(pattern, text):
            text = re.sub(pattern, rng.choice(options), text, count=1)
            return text[0].upper() + text[1:]
    return text


def add_little_pauses(text, rng):
    if rng.random() < 0.15:
        text = re.sub(r", (but|I guess|you know|though)\b", r"... \1", text, count=1)
    return text


def tag_moods(text, user_line):
    """A mood tag at the start, and a new one if a later sentence clearly feels different."""
    parts = common.sentences_in(text)
    sad_user = SAD_CONTEXT.search(user_line) is not None
    current = "sad" if sad_user else (common.text_mood(parts[0]) or common.default_mood(parts[0]))
    pieces = [f"[{current}] {parts[0]}"]
    changes = 0
    for sentence in parts[1:]:
        mood = common.text_mood(sentence)
        # After saying sorry, a gentle question is calm, not more sadness.
        if current == "sad" and sentence.endswith("?"):
            mood = "calm"
        if mood and mood != current and mood != "happy" and changes == 0:
            pieces.append(f"[{mood}] {sentence}")
            current = mood
            changes += 1
        else:
            pieces.append(sentence)
    return " ".join(pieces)


def style_reply(line, user_line, rng):
    """Returns the finished reply, or None if this line shouldn't be used."""
    text = common.contract(common.clean_speech(line))
    if common.invents_a_life(text) or common.REFUSAL.search(text) or common.LECTURE.search(text):
        return None
    if SAD_CONTEXT.search(user_line) and CHEERFUL_OPENER.search(text):
        return None
    text = common.keep_first_sentences(text, MAX_REPLY_WORDS, MAX_SENTENCE_WORDS)
    if not text:
        return None
    text = add_little_pauses(rewrite_opener(text, rng), rng)
    if text[-1] not in ".!?":
        text += "."
    reply = tag_moods(text, user_line)
    return None if common.reply_problems(reply, sounds_allowed=False) else reply


def add_a_sound(reply):
    """Puts one real sound after the first tag, where the feeling fits. Returns None if none fits."""
    mood = reply[1 : reply.index("]")]
    rest = reply[reply.index("]") + 2 :]
    if mood == "sad":
        return f"[sad] <sigh> {rest}"
    if mood == "playful":
        without_haha = re.sub(r"^Haha[,! ]*", "", rest)
        return f"[playful] <laugh> {without_haha[:1].upper() + without_haha[1:]}"
    if mood in ("calm", "serious") and rest.startswith(("Hmm", "Well")):
        return f"[{mood}] <breath> {rest}"
    if mood == "happy" and rest.startswith(("Oh me too", "Aw")):
        return f"[happy] <laugh> {rest}"
    return None


def read_conversations():
    csv.field_size_limit(10_000_000)
    for name in SPC_FILES:
        with open(common.DATASETS_DIR / "Synthetic-Persona-Chat" / "data" / name, encoding="utf-8", newline="") as file:
            for row_number, row in enumerate(csv.DictReader(file)):
                yield f"{name.split('.')[0]}-{row_number}", row["Best Generated Conversation"]


def split_lines(conversation):
    """The lines in order, or None if the two speakers don't take turns cleanly."""
    lines = []
    last_speaker = None
    for raw in conversation.split("\n"):
        if not raw.strip():
            continue
        match = re.match(r"\s*User ([12]):\s*(.*)$", raw)
        if match is None or match.group(1) == last_speaker or not match.group(2).strip():
            return None
        last_speaker = match.group(1)
        lines.append(match.group(2).strip())
    return lines


def make_candidates(stats):
    rng = random.Random(common.SEED)
    candidates = []
    for source_id, conversation in read_conversations():
        stats["conversations"] += 1
        lines = split_lines(conversation)
        if lines is None or len(lines) < 4:
            stats["dropped_bad_turns"] += 1
            continue
        if common.SEXUAL.search(conversation) or common.SLUR.search(conversation):
            stats["dropped_sexual_words_or_slurs"] += 1
            continue
        exchanges = rng.choice((2, 3, 3, 4))
        last_start = len(lines) - exchanges * 2
        if last_start < 0:
            exchanges = len(lines) // 2
            last_start = len(lines) - exchanges * 2
        start = 0 if rng.random() < 0.3 else rng.randint(0, last_start)
        window = lines[start : start + exchanges * 2]
        turns = []
        for index in range(0, len(window), 2):
            user_line = common.clean_speech(window[index])
            reply = style_reply(window[index + 1], user_line, rng)
            if reply is None or common.REFUSAL.search(user_line):
                turns = None
                break
            turns += [user_line, reply]
        if not turns:
            stats["dropped_line_failed_filter"] += 1
            continue
        if len(INTERVIEW.findall(" ".join(turns[1::2]))) > 1:
            stats["dropped_interview"] += 1
            continue
        candidates.append((source_id, turns))
    return candidates


def main_mood(turns):
    moods = set(re.findall(r"\[(\w+)\]", " ".join(turns[1::2])))
    for mood in ("sad", "serious", "playful", "excited", "calm", "happy"):
        if mood in moods:
            return mood
    raise ValueError(f"A reply has no mood: {turns}")


def opener(reply):
    words = re.sub(r"^\[\w+\] (<\w+> )?", "", reply).lower().split()
    return " ".join(words[:2])


def how_human(turns):
    """More reactions and pauses score higher; form-filling questions score lower."""
    replies = turns[1::2]
    score = sum(1 for r in replies if REACTION_FIRST.match(r)) + 0.5 * sum("..." in r for r in replies)
    score -= sum(1 for r in replies if "favorite" in r.lower()) + 0.5 * sum("so what" in r.lower() for r in replies)
    return score / len(replies)


def select(candidates, how_many, stats):
    rng = random.Random(common.SEED)
    rng.shuffle(candidates)
    by_mood = collections.defaultdict(list)
    for source_id, turns in sorted(candidates, key=lambda c: how_human(c[1]), reverse=True):
        by_mood[main_mood(turns)].append((source_id, turns))
    stats["candidates_by_mood"] = {mood: len(items) for mood, items in by_mood.items()}

    opener_limit = max(1, int(MAX_OPENER_SHARE * how_many * 3))
    opener_counts = collections.Counter()
    chosen = []

    def take(items, wanted):
        taken = 0
        leftovers = []
        for source_id, turns in items:
            openers = [opener(r) for r in turns[1::2]]
            if taken < wanted and all(opener_counts[o] < opener_limit for o in openers):
                opener_counts.update(openers)
                chosen.append((source_id, turns))
                taken += 1
            else:
                leftovers.append((source_id, turns))
        return taken, leftovers

    leftovers_all = []
    for mood, share in MOOD_SHARE.items():
        taken, leftovers = take(by_mood[mood], int(share * how_many))
        stats[f"taken_{mood}"] = taken
        leftovers_all += leftovers
    take(leftovers_all, how_many - len(chosen))
    stats["most_used_openers"] = dict(opener_counts.most_common(12))
    return chosen


def main():
    prompts = common.read_app_prompts()
    rng = random.Random(common.SEED + 1)
    stats = collections.Counter()
    rows = common.load_synthetic("casual", prompts)
    candidates = make_candidates(stats)
    print(f"  {len(candidates)} chats passed the filters")
    report = dict(stats)
    picked = select(candidates, max(0, TARGET_CHATS - len(rows)), report)
    for number, (source_id, turns) in enumerate(picked):
        system = prompts["base"]
        if rng.random() < 0.5:
            system = prompts["base"] + prompts["hint"]
            if rng.random() < SOUND_CHANCE_WHEN_ON:
                for index in rng.sample(range(1, len(turns), 2), len(turns) // 2):
                    with_sound = add_a_sound(turns[index])
                    if with_sound:
                        turns[index] = with_sound
                        break
        rows.append(common.make_example(f"casual-{number:05d}", f"spc:{source_id}", system, turns))
    rng.shuffle(rows)

    common.write_jsonl(common.OUT_DIR / "casual_train.jsonl", rows)
    common.write_samples(common.OUT_DIR / "casual_samples.txt", rows)
    (common.OUT_DIR / "app_prompts.json").write_text(json.dumps(prompts, ensure_ascii=False, indent=2), encoding="utf-8")
    report["chats_written"] = len(rows)
    (common.OUT_DIR / "casual_report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
