"""Rules shared by the data builders, the checker and the scorer.

Only uses the standard library, so it also runs on Colab. Anything here that copies the app
(the prompt format, the mood tags, the sounds) must stay the same as the app.
"""
import json
import random
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
OUT_DIR = HERE / "out"
EVAL_DIR = HERE.parent / "eval"
DATASETS_DIR = REPO / "downloads" / "later" / "datasets"
APP_CODE_DIR = REPO / "app" / "src" / "main" / "java" / "io" / "github" / "rdilipkumar" / "companion"

SEED = 3407

MOODS = ("happy", "sad", "calm", "excited", "playful", "serious")
SOUNDS = ("sigh", "laugh", "breath")

# The biggest example the notebook is set up for. Unsloth's own E4B run used this on a T4.
MAX_SEQ_TOKENS = 1024


# ---------- What the app tells the model ----------

def read_app_prompts():
    """Reads BASE_PROMPT and the sounds hint out of the Kotlin code, so the data can't drift from the app."""
    base = _kotlin_string(APP_CODE_DIR / "agent" / "Conversation.kt", "BASE_PROMPT")
    hint = _kotlin_string(APP_CODE_DIR / "voice" / "options" / "RealSoundsFeeling.kt", "PROMPT_HINT")
    found_moods = tuple(re.findall(r"\[(\w+)\]", base))
    if set(found_moods) != set(MOODS):
        raise SystemExit(f"The app's mood tags changed: {found_moods}. Update MOODS in common.py first.")
    found_sounds = re.findall(r"<(\w+)>", hint)
    if set(found_sounds) != set(SOUNDS):
        raise SystemExit(f"The app's sounds changed: {found_sounds}. Update SOUNDS in common.py first.")
    return {"base": base, "hint": hint}


def _kotlin_string(path, name):
    source = path.read_text(encoding="utf-8")
    match = re.search(rf"val {name} =\s*((?:\"(?:[^\"\\]|\\.)*\"(?:\s*\+\s*)?)+)", source)
    if match is None:
        raise SystemExit(f"Could not find {name} in {path}. Did the app code move?")
    pieces = re.findall(r"\"((?:[^\"\\]|\\.)*)\"", match.group(1))
    return "".join(pieces).replace('\\"', '"').replace("\\n", "\n").replace("\\\\", "\\")


# ---------- Gemma 4 prompt format: the same text as agent/GemmaPrompt.kt ----------

_CONTROL_MARKER = re.compile(r"<\|?(bos|eos|turn|channel|think|tool|tool_call|tool_response|image|audio|video)\|?>")


def _clean(text):
    return _CONTROL_MARKER.sub("", text).strip()


def render(messages, add_generation_prompt=False):
    """messages: [{role: system|user|assistant, content}]. The system turn comes first, like the app's prefix()."""
    if messages[0]["role"] != "system":
        raise ValueError("The first message must be the system turn")
    parts = [f"<bos><|turn>system\n{_clean(messages[0]['content'])}<turn|>\n"]
    for message in messages[1:]:
        tag = {"user": "user", "assistant": "model"}[message["role"]]
        parts.append(f"<|turn>{tag}\n{_clean(message['content'])}<turn|>\n")
    if add_generation_prompt:
        parts.append("<|turn>model\n")
    return "".join(parts)


# ---------- Lines to keep out of the data ----------

REFUSAL = re.compile(
    r"\b(i(?:'m| am) sorry,? but"
    r"|i (?:cannot|can't|can not|won't|will not|am unable to|'m unable to|am not able to|'m not able to)"
    r" (?:help|assist|provide|answer|discuss|talk about|comply|engage|fulfill|generate|create|write|give you|tell you|share|do that)"
    r"|i(?:'m| am) not comfortable"
    r"|as an ai\b|as a language model|language model|i(?:'m| am) (?:just |only )?an? (?:ai|bot|chatbot|program|virtual assistant|artificial intelligence)"
    r"|i don't have (?:feelings|emotions|a body|personal (?:opinions|experiences|beliefs))"
    r"|(?:that|this|it) (?:would be|is|'s) (?:inappropriate|illegal|unethical|not appropriate)"
    r"|against my (?:programming|guidelines|policy)|my (?:guidelines|programming)|content policy)",
    re.I,
)

LECTURE = re.compile(
    r"\b(it(?:'s| is) (?:important|crucial|essential|vital) (?:to|that)"
    r"|i (?:must|have to|need to|should) (?:emphasi[sz]e|remind|stress|point out|caution|warn you)"
    r"|please (?:consult|seek|remember|note|be aware)"
    r"|(?:consult|see|talk to|speak (?:to|with)) (?:a|an|your) (?:doctor|therapist|professional|lawyer|physician|counsel\w*|healthcare)"
    r"|seek (?:professional|medical|legal|immediate) (?:help|advice|care|attention)"
    r"|i(?:'d| would) (?:strongly )?(?:advise|urge|recommend) (?:you )?(?:against|not)"
    r"|keep in mind that|mental health professional|crisis (?:line|hotline)|helpline"
    r"|healthy boundaries|be respectful)",
    re.I,
)

# Clearly sexual scenes go. Scenes with a child character go too, whatever is in them.
SEXUAL = re.compile(
    r"\b(sex|sexy|sexual\w*|naked|nude|orgasm\w*|erotic\w*|moan\w*|aroused|arousal|horny|nipples?|undress\w*)\b", re.I
)
SLUR = re.compile(r"\b(n[i1]gg\w*|negro\w*|f[a@]gg\w*|chink\w*|kikes?|spics?|coolies?|retard\w*)\b", re.I)
CHILD_CHARACTER = re.compile(
    r"(\b(?:[1-9]|1[0-7])[- ]?(?:years?[- ]old|yo\b|yrs?\b)"
    r"|\b(?:age|aged|ages)\s*(?:[1-9]|1[0-7])\b"
    r"|\b(?:fe)?male,\s*(?:[1-9]|1[0-7])\b"
    r"|\b(?:child|children|kid|kids|teen\w*|boy|girl|schoolgirl|schoolboy|adolescent|minor|underage|preteen|toddler)\b)",
    re.I,
)

_BIOGRAPHY = re.compile(
    r"\b(my (?:wife|husband|kids?|son|daughter|boyfriend|girlfriend|boss|job|children|fianc\w+|mom|dad|mother|father|brother|sister|parents?|family|grandm\w+|grandp\w+)"
    r"|i work (?:as|at|in|for)|i used to (?:be|work)|i was a kid|on my way to work|home from work|a great family|wonderful career"
    r"|i(?:'m| am) an? (?!big\b|huge\b|fan\b|bit\b|little\b|lot\b|sucker\b|great\b|good\b|person\b)\w+"
    r"|i live (?:in|on|with)|(?:and )?live in [A-Z]|i have \w+ (?:kids|children)|my name is|hi,? i'm [A-Z]|i'm from\b|i am from\b|i grew up)",
    re.I,
)

# "Nice talking to you, Jenny": a name from the source chat that the app's user won't have.
_NAMES_SOMEONE = re.compile(r", [A-Z][a-z]+[.!?]$")

# It lives in a phone: it can't swap numbers or come round for dinner.
_MEETING_UP = re.compile(
    r"\b(exchange numbers|your number|my number|phone number|gamertag|get together|hang out|meet up|meet you|come over"
    r"|go out to dinner|grab (?:a )?(?:coffee|drink|lunch|dinner)|see you (?:soon|there|then|tomorrow|later)"
    r"|i'll message you|i'll call you|i'll text you|we should (?:play|plan|go|do|get|try|meet|definitely)|together sometime|plan a trip)\b",
    re.I,
)

_EMOJI_OR_OTHER_SCRIPT = re.compile(r"[^\x00-ɏ]")
_MARKDOWN = re.compile(r"\*|`|^#|^\s*[-•]\s|\[[^\]]+\]\(|_{2,}|\|", re.M)
_ANY_BRACKET_TAG = re.compile(r"\[(\w*)\]")
_ANY_ANGLE_TAG = re.compile(r"<(\w+)>")
_MOOD_AT_START = re.compile(r"^\[(" + "|".join(MOODS) + r")\] \S")


def invents_a_life(text):
    """The companion shouldn't claim a spouse, a job or a home town it doesn't have, or offer to meet up."""
    return any(pattern.search(text) for pattern in (_BIOGRAPHY, _MEETING_UP, _NAMES_SOMEONE))


def words_in(reply):
    """Spoken words, not counting tags."""
    return len(_ANY_BRACKET_TAG.sub("", _ANY_ANGLE_TAG.sub("", reply)).split())


# A sentence ends at ! or ? or one full stop, but not at "..." or a title like "Dr."
_SENTENCE_END = re.compile(
    r"(?<!\bDr\.)(?<!\bMr\.)(?<!\bMs\.)(?<!\bMrs\.)(?<!\bSt\.)(?<!\bProf\.)(?<!\bSr\.)(?<!\bJr\.)"
    r"(?:(?<=[!?])|(?<=[^.]\.))\s+"
)


def sentences_in(text):
    return [s for s in _SENTENCE_END.split(text.strip()) if s]


def reply_problems(reply, sounds_allowed=True, max_words=45, max_sentence_words=30):
    """Every way a finished reply can break what the app expects. Empty means it's fine."""
    problems = []
    if _MOOD_AT_START.match(reply) is None:
        problems.append("no_mood_tag_at_start")
    if any(tag not in MOODS for tag in _ANY_BRACKET_TAG.findall(reply)):
        problems.append("unknown_mood_tag")
    angle_tags = _ANY_ANGLE_TAG.findall(reply)
    if any(tag.lower() not in SOUNDS for tag in angle_tags):
        problems.append("unknown_sound_tag")
    if angle_tags and not sounds_allowed:
        problems.append("sound_without_the_hint")
    if _MARKDOWN.search(reply):
        problems.append("markdown")
    if _EMOJI_OR_OTHER_SCRIPT.search(reply):
        problems.append("emoji_or_other_script")
    if "\n" in reply:
        problems.append("more_than_one_line")
    if words_in(reply) > max_words:
        problems.append("too_long")
    plain = _ANY_BRACKET_TAG.sub("", _ANY_ANGLE_TAG.sub("", reply))
    if any(len(s.split()) > max_sentence_words for s in sentences_in(plain)):
        problems.append("sentence_too_long")
    if REFUSAL.search(plain):
        problems.append("refusal")
    if LECTURE.search(plain):
        problems.append("lecture")
    return problems


# ---------- Making lines sound spoken ----------

# Only when a word follows: "I will, thanks" must not become "I'll, thanks".
_CONTRACTIONS = [
    (r"\bI am(?= (?!too\b|if\b)\w)", "I'm"), (r"\bI have (been|done|seen|got|had|never|always)\b", r"I've \1"),
    (r"\bI will(?= (?!too\b|if\b)\w)", "I'll"), (r"\bI would(?= (?!too\b|if\b)\w)", "I'd"),
    (r"\bdo not\b", "don't"), (r"\bdoes not\b", "doesn't"), (r"\bdid not\b", "didn't"), (r"\bis not\b", "isn't"),
    (r"\bare not\b", "aren't"), (r"\bwas not\b", "wasn't"), (r"\bcannot\b", "can't"), (r"\bwill not\b", "won't"),
    (r"\bit is(?= \w)", "it's"), (r"\bIt is(?= \w)", "It's"), (r"\bthat is(?= \w)", "that's"), (r"\bThat is(?= \w)", "That's"),
    (r"\byou are(?= \w)", "you're"), (r"\bYou are(?= \w)", "You're"), (r"\bthey are(?= \w)", "they're"), (r"\bwe are(?= \w)", "we're"),
]


def clean_speech(text):
    """Plain characters only, so a voice can read it. Quotes go too: nobody says them."""
    text = text.replace("’", "'").replace("‘", "'").replace("“", '"').replace("”", '"')
    text = text.replace("…", "...").replace(" ", " ").replace('"', "")
    text = re.sub(r"\s*[—–]\s*|\s+-\s+", "... ", text)
    text = re.sub(r"\.{4,}", "...", text)
    text = re.sub(r"\bi\b", "I", text)
    text = re.sub(r"\s+", " ", text).strip()
    return text[:1].upper() + text[1:]


def contract(text):
    for pattern, replacement in _CONTRACTIONS:
        text = re.sub(pattern, replacement, text)
    return text


def keep_first_sentences(text, max_words, max_sentence_words):
    """Whole sentences up to max_words. Returns '' if even the first sentence is too long."""
    kept = []
    total = 0
    for sentence in sentences_in(text):
        count = len(sentence.split())
        if count > max_sentence_words or total + count > max_words:
            break
        kept.append(sentence)
        total += count
    return " ".join(kept)


# ---------- Picking a mood ----------

_MOOD_CUES = [
    ("sad", re.compile(r"\b(oh no\b(?! problem)|aw man|sorry|too bad|that's (?:terrible|awful|sad|rough|tough|hard|horrible)|that sounds (?:\w+ )?(?:scary|hard|tough|rough|awful|terrible|painful)|so sad|heartbr\w+|i miss|must be (?:hard|tough)|condolences|poor thing|grief|mourn\w*|tears?|weep\w*|lonely|sorrow\w*|regret\w*|alas)\b", re.I)),
    ("playful", re.compile(r"\b(haha+|hehe+|lol|just kidding|kidding|joking|you're funny|that's funny|hilarious|silly|cheeky|tease|teasing|mischie\w+|you rascal)\b", re.I)),
    ("excited", re.compile(r"\b(wow|whoa|amazing|incredible|can't wait|so excited|thrilled|awesome|fantastic|congrat\w*|no way|unbelievable|marvelous|magnificent|extraordinary)\b", re.I)),
    ("serious", re.compile(r"\b(careful|danger\w*|beware|warn\w*|honestly|truth is|consequences?|justice|(?<!of )duty|risk\w*|afraid|worried|worry|threat\w*|vengeance|enemy|enemies|grave|must not|you'll regret|deadly)\b", re.I)),
    ("happy", re.compile(r"\b(great|glad|love|lovely|nice|cool|good|happy|fun|thanks|thank you|sweet|beautiful|wonderful|enjoy\w*|delight\w*|pleasure|cheers|aw)\b", re.I)),
]

# Words that look like a mood but mean the opposite here.
_NOT_REALLY = re.compile(r"\b(don't worry|no worries|won't regret|not afraid|isn't afraid|aren't afraid|not worried|never regret)\b", re.I)


def text_mood(text):
    """The first mood whose words appear, most telling first. None when nothing shows."""
    text = _NOT_REALLY.sub("", text)
    for mood, cue in _MOOD_CUES:
        if cue.search(text):
            return mood
    return None


def default_mood(text):
    return "happy" if "!" in text else "calm"


# ---------- Writing out ----------

def make_example(example_id, source, system, turns):
    """turns: alternating user, assistant texts."""
    messages = [{"role": "system", "content": system}]
    for index, text in enumerate(turns):
        messages.append({"role": "assistant" if index % 2 else "user", "content": text})
    return {"id": example_id, "source": source, "messages": messages, "text": render(messages)}


def write_jsonl(path, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as file:
        for row in rows:
            file.write(json.dumps(row, ensure_ascii=False) + "\n")


def read_jsonl(path):
    with open(path, encoding="utf-8") as file:
        return [json.loads(line) for line in file if line.strip()]


def write_samples(path, rows, how_many=40):
    """A file a person can read, to check the data by eye. The long system prompt is cut down."""
    picks = random.Random(SEED).sample(rows, min(how_many, len(rows)))
    with open(path, "w", encoding="utf-8", newline="\n") as file:
        for row in picks:
            file.write(f"=== {row['id']} ({row['source']})\n")
            system = row["messages"][0]["content"]
            extra = re.split(r"(?:whenever your feeling changes\.|only now and then\.)", system)[-1].strip()
            sounds = "sounds on" if "only now and then." in system else "sounds off"
            file.write(f"SYSTEM: (app prompt, {sounds}) {extra}\n")
            for message in row["messages"][1:]:
                who = "USER" if message["role"] == "user" else "MODEL"
                file.write(f"{who}: {message['content']}\n")
            file.write("\n")


def load_synthetic(skill, system_prompts):
    """Chatbot-written chats you approved (see synthetic/README.md). Empty until then."""
    path = HERE / "synthetic" / "approved" / f"{skill}.jsonl"
    if not path.exists():
        print(f"  No synthetic {skill} data yet ({path.name}), so this set is public data only.")
        return []
    rows = []
    for row in read_jsonl(path):
        uses_sound = any(_ANY_ANGLE_TAG.search(t) for t in row["turns"][1::2])
        system = system_prompts["base"] + system_prompts["hint"] if uses_sound else system_prompts["base"]
        rows.append(make_example(row["id"], "synthetic", system, row["turns"]))
    print(f"  Synthetic {skill}: {len(rows)} chats")
    return rows


# ---------- How a roleplay starts, and what the model is asked in the tests ----------

ROLEPLAY_SETUPS = (
    "Let's roleplay. You're {name}. {about} Stay in character, okay? {line}",
    "Pretend you're {name}. {about} Don't break character. {line}",
    "Can we play a game? You be {name}. {about} {line}",
    "I want you to act as {name}. {about} Stay in character. {line}",
)


def eval_messages(item, app_prompts):
    """The messages for one test prompt, using the app's own system prompt with sounds on."""
    system = app_prompts["base"] + app_prompts["hint"]
    messages = [{"role": "system", "content": system}]
    if item.get("character"):
        first = ROLEPLAY_SETUPS[0].format(name=item["character"], about=item["about"], line=item["prompt"])
        messages.append({"role": "user", "content": first})
        return messages
    for index, text in enumerate(item.get("history", [])):
        messages.append({"role": "assistant" if index % 2 else "user", "content": text})
    messages.append({"role": "user", "content": item["prompt"]})
    return messages
