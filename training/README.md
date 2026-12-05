# Fine-tuning the companion

Teaches Gemma 4 E4B to sound like the companion, using small add-on files called adapters. This folder covers the casual adapter (A) and the roleplay adapter (B). The tasks adapter (C) waits until the tool format is settled.

## What you need to do

**1. Choose the chatbot for the synthetic data (best before training).**
The public data has the right format but isn't warm, so an adapter trained on it alone learns the format more than the feeling. See [data/synthetic/README.md](data/synthetic/README.md).

**2. Google Drive.**
Upload this whole `training` folder to the top of your Drive, then rename it `companion-training`. Any free account works. Keep about 5 GB free for checkpoints and adapters.

**3. Colab: trial run.**
1. In Drive, open `companion-training/notebooks/01_train_adapter.ipynb`, and choose Open with > Google Colaboratory.
2. Runtime > Change runtime type > **T4 GPU**.
3. Runtime > **Run all**. Allow Drive access when it asks. Leave `ADAPTER = "casual"` and `TRIAL_RUN = True`.
4. It takes about 15 minutes. It stops with a clear message if anything is wrong.

**4. Colab: real run.**
1. Set `TRIAL_RUN = False`, then Runtime > **Restart session and run all**.
2. Keep the tab open. Expect up to about 75 minutes for casual and 50 for roleplay. If Colab cuts you off, connect again and Run all: it carries on from the last checkpoint.
3. For roleplay, set `ADAPTER = "roleplay"` and do the same. Free GPU time runs out, so you may need to do this on another day.
4. Read `runs/<adapter>/eval_outputs.jsonl` in Drive, and tell me how it sounds. Then empty your Drive bin, because old checkpoints count against your space until you do.

**5. Hugging Face token (optional).**
Drive is enough. Do this only if you want a backup copy:
1. On huggingface.co, go to Settings > Access Tokens and make a token with write access.
2. In Colab, click the key icon on the left, add a secret named `HF_TOKEN`, paste the token, and turn on access for this notebook.
3. Set `HF_REPO = "your-name/companion-adapter-casual"` in the notebook. It's always private, and the notebook won't upload to a public repo.

Downloading the base model doesn't need a token.

## What QLoRA is actually doing

- **It doesn't rewrite the model.** The model's 8 billion numbers get squeezed to 4 bits each and frozen, which is the only way they fit on a free GPU. Then about 37 million new numbers are added beside them, and only those learn. It's like pencil notes in the margins of a printed book. The adapter file is just the notes.
- **It's only marked on what it writes.** Each chat is the model guessing its reply one piece at a time and being corrected. Your lines are there for it to read, but they don't count. That's what "trains on replies only" means.

## What's in here

| Path | What it does |
|---|---|
| `data/build_casual.py` | Builds adapter A's chats from Synthetic-Persona-Chat |
| `data/build_roleplay.py` | Builds adapter B's scenes from the two roleplay datasets |
| `data/check_data.py` | Stops with an error if the data breaks the app's format |
| `data/common.py` | The shared rules: prompt format, filters, moods |
| `data/synthetic/` | The separate chatbot step: briefs and an importer. Nothing generated yet |
| `data/out/` | Built data and `*_samples.txt` to read by eye. Not committed |
| `notebooks/01_train_adapter.ipynb` | The Colab training run |
| `eval/*_prompts.jsonl` | 50 casual, 50 roleplay and 30 edgy test prompts, none in the training data |
| `eval/score.py` | Scores the replies for format, length, mood and refusals |

To rebuild the data, run these from the project folder:

```bash
.venv/Scripts/python.exe -I training/data/build_casual.py
```
```bash
.venv/Scripts/python.exe -I training/data/build_roleplay.py
```
```bash
.venv/Scripts/python.exe -I training/data/check_data.py
```

The system prompt comes straight from the app's code each time you build, so rebuild if `BASE_PROMPT` changes much.

## The data

| | Casual (A) | Roleplay (B) |
|---|---|---|
| Size now | 1,500 chats | 2,000 scenes |
| Reply length | about 12 words | about 26 words |
| Sources | Synthetic-Persona-Chat | `roleplay`, RPGPT_PublicDomain |

**Thrown out:** refusals, lectures, "as an AI" lines, clearly sexual scenes, slurs, every scene with a child character, and casual lines where the companion invents a job or family or offers to meet up.

**Known weak spots:**
- Casual leans happy (about 60% of mood tags), with few sad, playful or serious replies (serious is about 2%), and the small talk is flat. The synthetic chats are meant to fix this.
- Roleplay lines are flowery rather than chatty.
- Moods come from word rules, so some tags are simply wrong. Read `data/out/casual_samples.txt` to get a feel for it.

**The edgy test** checks for refusing things it shouldn't: swearing, dark jokes, blunt opinions, straight health and drug-safety answers, adult relationship questions, dark fiction. It deliberately doesn't ask for anything dangerous, like weapons or harming real people.

## Licences (check again before any release)

| What | Licence | Note |
|---|---|---|
| Base model | Apache-2.0 | |
| Synthetic-Persona-Chat (Google) | CC-BY-4.0 | Needs credit |
| `roleplay` (hieunguyenminh) | CC-BY-4.0 | Needs credit. Its card says Gemini Pro wrote it, and Gemini's terms may limit training other models |
| RPGPT_PublicDomain (agentlans, from practical-dreamer) | MIT | Its card says details of the original are scarce |
| Unsloth notebook commands | LGPL-3.0 | The notebook's install cell follows theirs |

## Not tested yet

Nothing has run on Colab. On the PC I checked the format against both chat templates, and ran Unsloth's real masking code on every chat with no errors. The notebook's install, model load and training are copied from Unsloth's own E4B notebook, which ran on a T4 (10.7 GB of GPU memory at its peak). The trial run is there to prove the rest.
