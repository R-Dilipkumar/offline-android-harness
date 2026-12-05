# How this was built (so far)

Written 2026-11-02, at the end of Phase 2's first pass. Kept short on purpose.

## The idea
A private voice companion that runs only on your phone: you talk, it thinks, it talks back, and it can act on the phone.

```
mic → wake word → speech detector → speech to text → brain (LLM) → voice → speaker
```

Each arrow is a separate small model or step. That's the big lesson: **an "AI app" is usually several models in a chain, plus ordinary code joining them.**

## How it started
1. **Checked the phone first:** 12 GB RAM, a CPU with fast AI instructions, about 117 GB free.
2. **Checked the models' own docs:** that's why it's Gemma 4 E4B. Unsloth (a training tool) warns against QLoRA on Qwen3.5, the other candidate.
3. **Wrote a plan with fallbacks** before any code, one fallback per risky part.
4. **Phase 0, measure before building:** tested every model on the real phone, with no app yet.

## Tests, and what they told us

| Test | Result | So we... |
|---|---|---|
| Brain speed, E2B vs E4B | E2B 17.6 tokens/s, E4B 10.1, phone cool | You chose E4B: smarter, still fast enough |
| Thread count | 4 beat 6 and 8 | Use 4. More isn't always faster |
| Read batch size | 32 read 2.5× faster than the default 512 | Use 32. Check the defaults on your own hardware |
| OpenMP build option | 8–10% slower here | Turned it off, though llama.cpp's own example uses it |
| MTP helper model | No gain, and the 2-token setting was slower | Left it out |
| Heat, 15 min nonstop on the charger | Writing fell from 8.4 to 6.0 tokens/s, battery reached 45 °C | Still to measure in real use |
| Memory search speed | About 1 s per note chunk, 0.25 s per question | Fast enough |
| Wake word | 32/36 test clips caught, 0 false alarms in 44 min | Good. Hid 3 wake words in that audio to prove zero was real: all 3 caught |
| Voices alone | Kokoro too slow, Pocket and Supertonic OK | Dropped Kokoro |
| Whole loop on sample audio | 5 of 5 scenarios pass | The parts work together |
| Your real voice | It understood you and didn't set itself off | Echo cancelling seems to work |
| Supertonic while the brain writes | Default setting cut the brain to 3 tokens/s. A lighter setting fixed the speed but screeched | Went back to the default and limited how far ahead the voice prepares: about 8 tokens/s and clean |
| Voice quality, 40 test sentences | 2–3 steps hit full volume with up to 14% harsh noise; 5 steps is clean; 8 is no better | Use 5. Measure quality, not just speed |

**Where it stands in the app:** first word about 1 s when typing. First spoken word about 3.7 s after you stop talking (goal was 2.5 s). About 6 GB of memory.

## Snags, and the lesson from each

| What went wrong | Why | Lesson |
|---|---|---|
| Test sat stuck for hours | One wrong symbol in my script (`&&`), and I waited for a "finished" message without checking | Always give waits a time limit |
| My first fix for that failed | I guessed | Prove the cause with a tiny test before fixing |
| I told you the voice was 4× too slow | My script read the wrong number | Check the raw output before raising an alarm |
| App crashed at the first spoken word | The speech library needs a real class, not a Kotlin shortcut | Native code is picky, and a crash there kills the whole app |
| It lost your first words | A wake word is only recognized after you've said it | Keep the last 2.5 s of audio and listen again from there |
| Silent gaps in stories | My code made sentences one at a time | Prepare the next one while this one plays |
| "Okay," took 17.5 s | A comma tells the voice more is coming, so it kept going | End clauses with a full stop, and cap the length |
| Mood did nothing | That voice ignores its speed setting | Read the source when a setting seems to do nothing |
| App couldn't see the model file | A folder made over USB belongs to the wrong owner | Let the app create its own folders first |
| You couldn't answer my voice question | I used jargon and asked the wrong question | You said what you wanted ("feel human"), and that led to a better answer |
| It said the words "deep breath" out loud | The model invents its own sound names, and my filter only caught one-word tags | Assume a model will write things you didn't ask for, and clean its output |
| The voice screeched on your phone | I lowered a quality setting because the speed numbers looked great, and I can't hear | Measure quality too, and let a person check what you can't measure |

## Decisions, and who made them

| Decision | Who | Why |
|---|---|---|
| llama.cpp through our own small native layer | Me | The official binding can't save state or use grammars |
| Hybrid memory, Obsidian plus vectors | You and me | Your idea; keyword plus meaning search finds more |
| E4B over E2B | You | Smarter, about 1 s more to first word |
| Every voice and listener in its own file | You | So any option can be removed cleanly later |
| Supertonic as the default voice for now | Me | You liked both. It has real sounds and is quicker in the full loop |

## QLoRA: what actually happened
**Not skipped, but also not started,** and I should have told you that clearly. It's Phase 7 of the plan.

- **Done so far:** 4 training datasets downloaded, and the base model's settings.
- **Not done:** no training scripts, no adapters. The brain on your phone is the plain abliterated model, not fine-tuned.
- **Timing:** casual and roleplay could start now. Tasks needs the tool format from Phase 4 first.
- **Why it matters to you:** the casual adapter is what would teach it to *talk* like a person. Right now that comes only from its written instructions.

## Words worth knowing
- **Model:** a huge pile of numbers that turns input into output.
- **Token:** the piece of text a model reads and writes, about ¾ of a word.
- **Quantization (Q4):** storing those numbers more coarsely so the model fits on a phone. A little quality for a lot of speed.
- **Abliterated:** a model with its "refuse this" behaviour removed.
- **LoRA / QLoRA:** train a small add-on instead of the whole model. QLoRA does it on a smaller version of the model, so it fits a free GPU.
- **Context:** what the model can hold in mind at once (4,096 tokens here).
- **Prefix cache:** saving the model's memory of text it has already read, so it needn't read it again. That's why replies start in 1 s.
- **RTF:** time to make audio ÷ length of the audio. Under 1 keeps up.
- **VAD:** a tiny model that only answers "is someone talking?"
- **System prompt:** the standing instructions the model reads before your message.

## Working with AI efficiently
1. **Say the goal, not the method.** "It should feel human" got further than any technical question I asked you.
2. **Ask "how do you know?"** I was confidently wrong twice here. Evidence caught it.
3. **Ask "what's not done?"** You caught the QLoRA gap by asking. AI tends to report what it did, not what it didn't.
4. **"Is it stuck?" is a good question.** It tells me to go and check.
5. **Say when you're confused.** A bad question is my mistake, and clearing it up saves time.
6. **Be the eyes and ears.** I can't hear audio or feel a wait. Your reaction is real data.
7. **Test on the real thing, early.** Most snags here never showed up until the phone.
8. **Keep a notes file.** `session.md` is why this survives long sessions.
