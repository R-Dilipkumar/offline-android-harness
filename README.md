# Rodeai

<img src="docs/logo.png" alt="Rodeai logo: a phone inside a horseshoe" width="96">

**A private AI assistant that lives on your Android phone and actually uses it for you.**

Ask in plain words: "turn on Do Not Disturb", "text mom I'll be late", "is Wi-Fi on?". Rodeai understands, picks the right tool and does it on your phone: it opens apps, changes settings, writes messages, and taps and types in other apps. The AI model runs entirely on the phone, so it works offline, needs no account, and nothing you say ever leaves your device.

![License: MIT](https://img.shields.io/badge/license-MIT-blue)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
![Runs offline](https://img.shields.io/badge/runs-100%25%20offline-1E7A4C)
![llama.cpp](https://img.shields.io/badge/llama.cpp-b12020-black)
![Status: early](https://img.shields.io/badge/status-early%20(0.1.0)-orange)

<p>
  <img src="docs/screenshots/chat.png" alt="Asking Rodeai whether Wi-Fi is on: it checks the phone's status and answers" width="260">
  <img src="docs/screenshots/abilities.png" alt="The Abilities tab: what works on this phone right now" width="260">
  <img src="docs/screenshots/tools.png" alt="The tools list: every tool the model can use, each with its own switch" width="260">
</p>

### Why try it

- **Truly private.** The model runs on your phone. No cloud, no account, no tracking; the internet is used only when you download a model.
- **It does things, not just chat.** Over 30 built-in tools: apps, settings (Wi-Fi, Bluetooth, Do Not Disturb, brightness, battery saver…), messages, calls, maps, files, timers, notes, a daily diary, and the screen itself.
- **Power without root.** With [Shizuku](https://github.com/RikkaApps/Shizuku) it gets the same control as a computer over USB, under safety rules written in code: risky steps ask you first, dangerous ones never run.
- **Make your own tools.** Describe a tool in plain words and the model drafts it, or build it by hand. Switch any tool on or off.
- **Your model, your rules.** Download Gemma 4 in one tap or bring your own GGUF file. Every instruction the model gets is visible, and editable in developer mode.
- **Free and open source.** MIT licence, built with Kotlin and llama.cpp.

*Rodeai* ("ro-day-eye") is rodeo + AI: you hold the reins, a local model rides your phone.

> **Status:** early (version 0.1.0). It works end to end, but it has been tested on one phone so far (POCO X7 Pro, Android 16, HyperOS 3). There's no ready-made APK yet; build it from source (below). A release is coming.

---

## What it can do

The **Abilities** tab in the app checks your phone and shows which of these are ready right now.

**On its own (no special permission)**
- Open apps, links, web searches and settings pages; set timers and alarms; copy text to the clipboard
- Write an SMS or WhatsApp message with the text filled in, open the dialer with a number, get directions in the map app (it never sends or calls by itself)
- Tell the time and date, and how the phone is: battery and charging, internet, Wi-Fi, Bluetooth, airplane mode, location, Do Not Disturb, ringer, volume, brightness, dark mode, free storage and memory, Android version, time since restart
- Change the volume, play, pause or skip music, and switch the flashlight
- Keep lists, notes, facts about you and a diary with one plain text file per day, read any note by its title, and search them later. They live in the app's own folder, or in your [Obsidian](https://obsidian.md) vault if you pick one.

**With a permission** (Android asks you once)
- Find people by name for messages and calls (Contacts)
- List, read, write and delete files in your storage, like Download and Documents (All files access). Deleting, or replacing a file's text, asks you first.

**With screen control** (Android's accessibility service; you switch it on)
- Read what's on the screen, as text
- Tap, type and scroll in any app; press back, home, recent apps, notifications; lock the screen; take a screenshot
- A floating chat bubble over other apps, so you can ask without leaving the app you're in. A request made from the bubble includes the screen you're looking at.
- Optional rings that show exactly where it touches

**With Shizuku** (adb-level access, no root)
- Do Not Disturb, Wi-Fi, Bluetooth, mobile data, airplane mode, dark mode, auto-rotate, location, brightness, battery saver, screen timeout
- Fully close (force stop) apps
- Read what **any** setting is set to, even developer options ("what's the animator duration scale?"): it searches all of Android's settings by the words you use
- **Phone settings** in the Abilities tab: every Android setting (system, secure and global) in one searchable, **read-only** list. To change one, tap it and *Make an action* (see [Tools and actions](#tools)).
- **Your own actions** that run a shell command
- **Shell** (a power feature, off until you switch it on): runs one Android shell command at a time for anything the other tools can't do, like `dumpsys battery`, `getprop` or `settings put`. A safety policy in the app's own code (not the model) decides what each command may do; see [Safety](#safety).

## Do you need Shizuku?

No. Shizuku is optional. Without it the app is still a full assistant that can use other apps through screen control. Shizuku adds one-step settings changes and shell commands.

| What you ask for | Without Shizuku | With Shizuku |
|---|---|---|
| Open apps, links, web searches, settings pages, timers, alarms, copy text | ✅ | ✅ |
| Write an SMS or WhatsApp message, open the dialer, directions | ✅ | ✅ |
| Time, date and phone status (battery, internet, Wi-Fi, Bluetooth, storage, memory…) | ✅ | ✅ |
| Volume, play / pause / skip music, flashlight | ✅ | ✅ |
| Notes, lists, facts, diary, search your notes | ✅ | ✅ |
| Files in your storage | ✅ with All files access | ✅ with All files access |
| Your own tools that open a link | ✅ | ✅ |
| Read the screen; tap, type and scroll in other apps; back, home, notifications | ✅ with screen control | ✅ with screen control |
| Floating chat bubble over other apps | ✅ with screen control | ✅ with screen control |
| Do Not Disturb, Wi-Fi, Bluetooth, mobile data, airplane mode, dark mode, auto-rotate, location, brightness, battery saver, screen timeout | Opens the right settings page for you to flip the switch | ✅ switched directly, in about a second |
| Fully close (force stop) an app | ❌ | ✅ |
| Read any setting's value, even developer options | ❌ | ✅ |
| Your own tools that run a shell command | ❌ | ✅ |
| Shell commands: battery health, storage, system details, any setting, media keys | ❌ | ✅ with *Shell* switched on |
| Switch NFC | Opens the NFC page | Opens the NFC page on Xiaomi phones (HyperOS blocks the command); untested elsewhere |

**What Shizuku is:** a free app that gives apps you approve the same access a computer has over USB debugging (adb). It needs no root and no unlocked bootloader.

**Why some people skip it:**
- It has to be started again after every phone restart, through Wireless debugging or a USB cable.
- Every app you allow in Shizuku gets that power, so only allow apps you trust.
- On Xiaomi / HyperOS phones one more developer option is needed.

**What Shizuku still can't do:** anything that needs root, such as reading other apps' private data or changing the system itself. It can't survive a restart, and it can't get past what a phone maker blocks (for example NFC on HyperOS).

**Rooted phones:** [Sui](https://github.com/RikkaApps/Sui) gives the same Shizuku access through Magisk, and the app accepts it.

**Neither Shizuku nor screen control?** It still opens apps and settings pages, sets timers and alarms, controls music and volume, keeps notes and lists, and chats.

## What it can't do (yet)

- **Small models pick tools less well.** Any GGUF chat model can now use the tools through its own chat template, but tiny ones (under about 2B) often guess instead of calling a tool unless you name it. Gemma 4 E2B or E4B is still the best tested.
- **It won't unlock your phone.** With the screen off and a PIN, only safe read-only tools run.
- **It doesn't send messages by itself.** The `message` tool opens SMS or WhatsApp with the text filled in; you tap Send, or it can tap Send with screen control on. WhatsApp has no public way to send in the background. Planned: replying through WhatsApp's own notification, which works with the screen off.
- **It can't switch NFC on HyperOS phones.** Xiaomi blocks the command, so it opens the NFC settings page instead.
- **It doesn't understand pictures yet.** Gemma 4 can read images, and that's planned. Acting on the screen uses text on purpose: in tests, small models found the right button far more often from a short text list than from a screenshot.
- **Voice is experimental.** English only. The wake phrase is yours to pick (Models > Wake word).
- **It's not fast.** On a 2025 mid-range phone (Dimensity 8400) it starts acting about 1 second after you ask, and each step that reads the screen takes about 5 seconds. A three-step task in another app took about 20 seconds. See [Speed](#speed) for start-up times.

## Which model to use

You need one model file (GGUF). The **Models** tab can download the suggested one for you.

| Model | Size | Good for |
|---|---|---|
| **Gemma 4 E2B** (default download) | 2.8 GB | Most phones with 8 GB of memory or more. Quick, decent at choosing tools. |
| Gemma 4 E4B | 4.6-5.2 GB | Phones with 12 GB of memory. Smarter and better at multi-step tasks, a bit slower. Scored 97% on the app's own tool test. |
| "Abliterated" Gemma 4 E2B / E4B | same | Versions with refusals removed. Not downloadable in the app; copy your own GGUF in. What a model will or won't do is your choice and your responsibility. |

- Use **Q4_0** files on Arm phones: in tests it was faster than Q4_K_M.
- To use your own file, copy the `.gguf` into `Internal storage/Harness/models`, then pick it in the Models tab.
- Models fine-tuned from Gemma 4 (for example NVIDIA's Nemotron 3.5 Bolt E4B) should work, but haven't been tested yet.

## Model files: what runs here

AI models come in many file types. A phone can only run a file if the app has an engine that reads that type. This app has two engines today: **llama.cpp** for text models and **sherpa-onnx** for voice models.

| File type | What it is | Here |
|---|---|---|
| **GGUF** (`.gguf`) | The common file for text models in llama.cpp, LM Studio and Ollama. Almost every new open model appears as GGUF within days, from tiny 0.3B models up. | ✅ Text models: any GGUF chat model with its own chat template (Qwen, Llama, Mistral, Phi, Gemma…) can use the phone tools. Gemma 4 uses a hand-made format whose instructions are saved between starts, so it starts fastest. Image readers (`mmproj-*.gguf`) and LoRA adapters are planned. |
| **ONNX** (`.onnx`) | A common file for speech models. | ✅ Listening and voice models through sherpa-onnx: the built-in ones, or your own (see below). |
| **safetensors** (`.safetensors`) | Raw weights from Hugging Face, made for PC frameworks with a big GPU. | ❌ for text and voice: convert it once on a PC or in Colab with llama.cpp's `convert_hf_to_gguf.py`, then shrink it with `llama-quantize` (Q4_0 runs best on Arm phones). 🔜 Image models (Stable Diffusion) can load safetensors directly once the image add-on exists. |
| **PyTorch** (`.bin`, `.pt`, `.pth`) | Older raw weights for PC frameworks. | ❌ Convert to GGUF. Never open these from a source you don't trust: the format can run code when it loads. |
| **LiteRT-LM / MediaPipe** (`.litertlm`, `.task`) | Google's on-device format, able to use a phone's graphics chip. | ❌ for now. A possible second engine if a speed test on real phones shows a clear gain. |
| **TensorFlow Lite** (`.tflite`) | Small single-task models (classifiers, detectors). | ❌ |
| **ExecuTorch** (`.pte`), **MNN** (`.mnn`), **MLC** | Other phone engines from Meta, Alibaba and the MLC project. | ❌ Each would need its own engine inside the app. |
| **Core ML, MLX** | Apple's formats. | ❌ iPhone and Mac only. |
| **GPTQ, AWQ, EXL2** | Shrunk models for NVIDIA graphics cards. | ❌ Desktop GPU only. |
| **Old GGML** (`.bin` from before 2023) | GGUF's predecessor. | ❌ Convert to GGUF. |
| **Qualcomm QNN binaries** | Snapdragon AI-chip files. | ❌ Snapdragon only, and not supported here. |

**Picking a GGUF:** Q4_0 is the fastest on Arm phones. The model's licence travels with it, so check it.

### Voice: four jobs, one section each

Hands-free voice uses four small models, each in its own section of Models: **Wake word** (listens for your phrase), **Speech detector** (notices when you start and stop talking), **Listening** (speech to text) and **Voice** (text to speech). Each section shows the one in use, the built-in ones (with a download button), your own, and **Add your own**: pick an unpacked [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) model folder and the app copies it in and checks it's the right kind.

| Job | Your own model folder needs |
|---|---|
| Wake word | a zipformer keyword spotter: `encoder`, `decoder` and `joiner` `.onnx` files and `tokens.txt` |
| Speech detector | one `.onnx` file (Silero-style VAD) |
| Listening | transducer (Zipformer, Parakeet…): `encoder`, `decoder`, `joiner` `.onnx` and `tokens.txt`; Whisper: `encoder` and `decoder` `.onnx` and `tokens.txt`; SenseVoice: a folder with "sense" in its name, one `.onnx` and `tokens.txt` |
| Voice | Piper or VITS: one `.onnx` and `tokens.txt` (plus `espeak-ng-data`); Kokoro: an `.onnx`, `voices.bin` and `tokens.txt` |

**Your own wake phrase:** type it under Wake word (two words or more, like "Hey Rodeai"). The app spells it with the wake model's own word pieces, read from its `tokens.txt`; for every phrase tried this matched the model's official splitter exactly, so no PC step is needed.

## Getting started

1. **Install** the app (build it from source for now, see below).
2. **Pick a model:** open the Models tab and download Gemma 4 E2B, or copy your own GGUF file in.
3. **Try it:** type "set a timer for 5 minutes" in the Chat tab.
4. **Optional, screen control:** Settings > Screen control > Turn on. On Android 13 and newer, sideloaded apps first need *App info > ⋮ > Allow restricted settings*.
5. **Optional, Shizuku:** install [Shizuku](https://github.com/RikkaApps/Shizuku), start it (Wireless debugging, or USB), then tap *Allow Rodeai* in Settings. Shizuku stops whenever the phone restarts, so start it again after each restart. On **Xiaomi / HyperOS** phones also turn on *Developer options > USB debugging (Security settings)*, or tapping and typing through Shizuku won't work. On Android 17, use a Shizuku fork such as thedjchi's; the official app doesn't support it yet.
6. **Optional, notes folder:** it keeps notes in its own folder by default. To use your Obsidian vault instead: Settings > Notes folder > pick the vault. The app can only see that folder.
7. **Optional, keep the model ready:** Settings > Speed. See [Speed](#speed).
8. **Optional, look:** Settings > Appearance has six themes, each with its own colours and fonts: Classic light and Classic dark (shared with [App Control](https://github.com/R-Dilipkumar/shizuku-app-control)), Midnight, Paper, Terminal (all monospace) and Clear (high contrast). Pick a text size (small, medium or large), or switch on *Match phone's light / dark*. The fonts are bundled, so they work offline.

## Safety

- **It asks first before risky steps:** sending, paying, deleting, uninstalling, calling, raw taps and any shell command it doesn't know. An Allow / Don't card appears in the app and in the bubble; no answer in 2 minutes counts as no.
- You can turn asking off (Settings > *Ask before risky actions*) to let it act right away when you ask for something directly. Every action still shows under the reply.
- **Per tool:** in the Abilities tab, any tool can be switched off, or set to *Ask me before it runs*.
- **Some things never run,** whatever the model or you say: turning off USB debugging (it would cut off Shizuku), changing the lock screen, factory reset, removing or disabling the phone's core system apps, `kill`.
- **Shell rules:** one command at a time, no pipes, `;`, `&&` or `$`, and long output is shortened. The rules live in [`ShellPolicy.kt`](app/src/main/java/io/github/rdilipkumar/companion/connectors/shell/ShellPolicy.kt) and are covered by unit tests.
- While the phone is locked, only tools that just read can run.

## Nothing hidden

- **Settings > What the model is told** shows the exact instructions and tool list sent before every request.
- **Every action** the model takes is listed under its reply, with the tool's answer.
- **Abilities tab:** what works on this phone right now, with a *Set up* button for each missing permission, and every tool the model can use: what the model reads about it, its values, a switch, and *Try it now*.
- **Developer settings** (hidden to keep beginners safe): in Settings, tap the version number under *About* 7 times. You can then edit the model's instructions and each tool's description (each with a reset), change the temperature, and change the most tool steps per request.
- **Reset to default** in Settings puts every setting back as it was at install. Your notes and models stay.

## Privacy

- Runs offline. The only network use is downloading a model or a voice part from Hugging Face or GitHub, and only when you tap Download.
- No accounts, no analytics, no ads.
- Your chats live only in the app's memory. Your notes, lists and diary are plain text (Markdown) files in the app's own folder, or in the vault you picked. The search index lives in the app's own storage.

## Memory

The model itself forgets everything when a chat ends, so the app keeps memory as **plain text (Markdown) files**, with one diary file per day. By default they live in the app's own folder (`Android/data/io.github.rdilipkumar.companion/files/Memory`). To keep them in your [Obsidian](https://obsidian.md) vault instead, or any other folder, pick it in Settings. It isn't an Obsidian plugin and needs no Obsidian account: Obsidian simply shows the same files, and they sync however you already sync them.

| File | What goes in it |
|---|---|
| `Lists/Groceries.md` (one file per list) | Checkbox lists: "add milk to groceries", "tick off eggs" |
| `Harness/Notes/` | Notes it writes when you ask |
| `Harness/Memory.md` | **The memory note**: what it remembers about you, one line per fact under headings (About you, People, Preferences, Places, Dates, Projects, Other). Up to 1,500 characters of it go at the end of the model's instructions, so it knows them in every chat, even after a restart. "Remember…" adds a line, a newer fact about the same thing replaces the old one ("favourite colour is blue" replaces "…teal"), and "forget…" removes it. Each change makes it re-read only that end of the instructions (about 15 seconds on a phone). See, delete or edit the lines in Abilities > *What it remembers*, or in Obsidian. Facts from the older `Harness/Core.md` are moved in once. |
| `Harness/Logs/2026-12-11.md` (one per day) | A diary: each request, what it did, and its reply. "What did I ask yesterday?" reads this. |
| Any other `.md` file in the folder | Your own notes. "What's in my roadmap note?" reads one by its title (`note_read`), and search finds words in all of them. It only writes inside `Harness/` and `Lists/`. |

- **Search:** a keyword index (SQLite FTS5) of every Markdown file in the folder, kept in the app's own storage and refreshed before each search.
- **Privacy:** Android's folder picker means the app can only see the folder you chose.

**Not built yet:**
- Search by meaning ("that thing about the car" finds "service appointment"), using a small embedding model such as EmbeddingGemma (300M).
- Looking up memory by itself before each answer, saved chats with a New chat button, and structured memory notes with properties for Obsidian Bases (plan v5).
- Saved chats.
- A tidy-up while charging that sums up old diaries.

## Tools

Everything the model does goes through a **tool**: a name, a description the model reads to decide when to use it, and the values it fills in. The Abilities tab lists every tool, grouped by connector, with a search box.

**A small core, everything else when you want it.** Only eight tools are on from the start, so a small model stays quick and accurate (instructions about 2,000 tokens; a full read after an update about 1½ minutes):

| On from the start | Does |
|---|---|
| `open_app`, `open` | Open an app; a website, web search, Settings page or directions |
| `date_time`, `phone_status`, `read_setting` | The time; how the phone is; what any Android setting is set to |
| `memory`, `search_notes` | Save or forget a fact in the memory note; search everything you wrote |
| `make_action` | Make a new action from your words (see below) |

Switch on in Abilities when you need them: `clock`, `message`, `phone_setting`, `media_control`, `close_app`, `list`, `note`, `read_diary`, `files`, the screen tools and `shell`. Similar jobs share one tool with an *action* choice (`list` adds, reads or ticks off), which keeps the instructions short.

The Shell can do much of what the fixed tools do, but a small model picks a named tool far more reliably than it writes the right command, so common jobs keep their own tool and the Shell is for the rest.

**Tools and actions.** A *tool* is how something is done (`phone_setting`, the Shell, a `settings put` command). An *action* is a named thing you want done, like "turn on reading mode", that you make yourself on top of a tool. Phone settings can't be changed by hand in the app: you make an action for a setting first, so every change has a name, asks you before it runs and lands in the log.

**Make your own action** (Abilities > *Your actions* > *Make an action*, tap a setting under *Phone settings*, or just ask in the chat: "make an action that adds a note to Google Keep"). An action made in the chat is saved **switched off**: check it in Abilities, then switch it on. An action does one of four things:
- **Runs one shell command** (needs Shizuku), like `settings get global {key}`. Each `{value}` is filled in by the model as one word of the command, so a value can never add commands. It runs under the same safety rules as the Shell: reading runs, risky commands ask first, blocked ones never run.
- **Opens one link**, like `https://www.youtube.com/results?search_query={query}`, `tel:`, `geo:` or an app's own link. Values are encoded into the link. `file:`, `content:`, `intent:` and `javascript:` links aren't allowed.
- **Sends one intent to another app**, written as an `intent:` URI, like `intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end`. This reaches most apps without any permission: share text to Keep, open a new calendar event, and so on. Values are encoded so they can't change the intent, and an intent can't point back into this app or carry a hidden second intent.
- **Runs one command in [Termux](https://f-droid.org/packages/com.termux/)**: real bash, Python, curl or your own scripts, without Shizuku. Each `{value}` goes in as one quoted word. Needs the Termux app, its permission (Abilities > *Set up*) and `allow-external-apps = true` in `~/.termux/termux.properties`.

**Connectors** are sets of actions for one app, saved as one JSON file you can share. Abilities > *Your actions* > *Add a connector* has examples (Google Keep, Calendar, Spotify and YouTube search, Termux), or pick a file someone shared; *Export* saves all your actions as one. Added actions start switched off and, except links, ask before each run.

You can fill it in by hand, or describe it in plain words and let the loaded model draft it. Check a draft before saving: small models get some wrong. *Try it* runs it before you save it. A new action that changes something asks you before every run (you can switch that off per action). Your actions are kept in the app's own storage.

**What works and what doesn't when an action changes a setting:**
- Android settings are partly a record, not a switch. Some take effect when written (`screen_off_timeout`, `font_scale`, `window_animation_scale`). Others are owned by a system service that ignores or reverts a direct write: for example `zen_mode` (Do Not Disturb) is put back by Android, which is why the built-in `phone_setting` tool uses the notification service instead. HyperOS also refuses some writes, like battery saver while charging.
- So the app reads every setting back after a change. The log shows the value before and after, and a change that didn't take says so.

**Log** (Abilities > *Log*). Every tool call (from the chat, *Try it* or the floating panel), every changing command sent through Shizuku, and every setting change with its value before and after, newest first, searchable. A setting change has a **Put back** button that restores the old value (asked first, and logged too). The log keeps the newest 2,000 entries in the app's own storage and never leaves the phone.

## Speed

Measured on a POCO X7 Pro (Dimensity 8400, 12 GB) with Gemma 4 E4B:

| When | How long |
|---|---|
| Opening the app | About 10 s to load the model; its instructions come back from a saved copy in under 0.1 s |
| The first start after an update, or after switching a built-in tool on or off | About 3 minutes: it has to read all its instructions and tool descriptions again (about 3,700 tokens, 173 s measured on a warm phone at 41 °C). A progress bar shows how far it is. Switching back to a set of tools it has seen before is instant. |
| After saving a fact or changing your own actions | A few seconds (2.6 s measured): the memory note and your actions go at the end of the instructions, so only that part is read again |
| Coming back after using other apps | Xiaomi phones close the app soon after you leave it, so it loads again (about 10 s). With **Keep the model ready** on (Settings > Speed, off by default), it stays loaded and answers at once, with a notification showing. The cost: the model's memory stays in use (about 6 GB with E4B, less with E2B). |

Reading picks its own thread count: every so often it times one batch with all 8 cores against one with 4 and keeps the faster, trying 8 again less and less often while it keeps losing. All 8 can win on a cool phone (42 vs 36 tokens/s in a bench), but once the phone is warm the slow cores drop to 1.2 GHz and 8 threads lose badly (in the app at 37 °C: 2-5 vs 23-29 tokens/s). On a phone that's short of free memory, Android also drops parts of the mapped model and reads them back, which slows reading further: closing other heavy apps helps. HyperOS stops any app that uses more than 6 GB, even on screen. Right after loading, Android counts up to 2.7 GB of the model file's cached pages against the app (6.5-6.8 GB in all), so the app drops those pages after loading and whenever it passes 5 GB (back to about 3.4 GB); Android reads back only the few it needs. Reading the whole model into the app's own memory was tried and hits the limit. The smaller E2B reads about twice as fast as E4B.

## How it works

```
you type ─▶ the brain on the phone (llama.cpp) ─▶ tool call ─▶ connector ─▶ result ─▶ brain ─▶ reply
                       ▲                                                  │
                       └─────────────── up to 10 steps per request ───────┘
```

- **Brain:** [llama.cpp](https://github.com/ggml-org/llama.cpp) (b12020), built for Arm CPUs with KleidiAI, through a small JNI layer of its own (`app/src/main/cpp`). The instructions part of the prompt is saved to disk in two parts (the stable start, and the often-changing end with your facts and your own tools), and the last few versions are kept, so later requests start in about a second.
- **Any brain:** Gemma 4 uses a hand-made prompt format whose instructions are saved between starts. Any other GGUF model is spoken to through its own chat template (llama.cpp's common chat code builds the prompt from OpenAI-style messages and tools, and parses the model's tool calls as it writes), so Qwen, Llama, Mistral, Phi and others can drive the phone too.
- **Four layers:** a fixed **kernel** (the engines, the brain's loop, memory, safety and the log), a few **primitives** that need code (link, intent, shell, screen, files, Termux), **actions** that are data (a name, a description, a template, its values), and **connectors** that group actions for one app into one shareable file. Built-in connectors (Apps, Messages, Notes and lists, Phone, Files, Shell, Screen) and installed connector files show up the same way in Abilities, each with what it needs and a way to set it up. Each tool declares a risk level (read, change, danger) and can be switched off on its own.
- **The brain makes its own arms:** `inspect_app` finds what an app accepts (shared text, new events, searches, its own links) and `make_action` turns that into an action, saved switched off until you check it.
- **The screen as text:** the accessibility service turns the screen into a short numbered list ("3. button SAVE"). The model taps by number, and every action returns the new screen.
- **Retries that fix small-model habits:** if the model writes a tool name as plain text, only promises to act ("I will…"), or says it can't do something a tool may cover ("I can't open the camera"), the app asks again with the tool call already started. Refusals like "I can't help with that" are left alone.

## Build from source

Needs Android Studio (or the Android SDK command-line tools), JDK 17, Android SDK 36, NDK `30.0.16248370` and CMake `4.1.2`.

```bash
git clone https://github.com/R-Dilipkumar/offline-android-harness
cd offline-android-harness
bash scripts/setup_third_party.sh    # llama.cpp b12020, KleidiAI v1.32.0, sherpa-onnx 2.0.1 AAR (checked)
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest          # unit tests
```

- Phone builds are arm64 only. For an x86_64 emulator, add `-Pcompanion.abis=x86_64`.
- **Tool test on a computer:** start llama.cpp's `llama-server -m <gguf> -c 8192 --port 8089 --jinja --reasoning off`, then run `AGENT_EVAL_URL=http://127.0.0.1:8089 ./gradlew testDebugUnitTest --tests "*AgentToolChoiceEval*" --rerun`. Add `AGENT_EVAL_SHELL=1` to include the Shell tool. Reports go to `bench/results/`.
- Debug builds have an adb-only test hook (it needs the `DUMP` permission, so only adb can use it), for example: `adb shell am broadcast -a io.github.rdilipkumar.companion.TEST -p io.github.rdilipkumar.companion --es tool shell --es arg_command "'dumpsys battery'" --es arg_find level`.

## Tested so far

- **Phone:** POCO X7 Pro (Dimensity 8400, 12 GB, Android 16, HyperOS 3). Screen control, the floating bubble, Shizuku, Shell, every phone setting, ask-first, opening, closing and uninstalling apps, all on the real phone. Since 2026-12-11 also: the time and status tools, reading any setting, copy text, links, dial, SMS and WhatsApp (opened, never sent), directions, every file tool with its edge cases, your own tools (saving, running, ask-first, a blocked command, model drafts), the start-up times above, and keep-ready. Not yet tried on the phone: lock screen, screenshot and the Contacts permission.
- **PC tool test** (Gemma 4 E4B, 98 requests, 21 tools after merging, 2,735 tokens of instructions): 97% right (it was 96% with 35 tools and 3,699 tokens). Screen steps: 2 of 4. Merging the screen tools, phone status with settings, and the diary with search into one tool each dropped it to 82%, so those stay separate.
- **Unit tests:** 137 pass.
- **Look:** every tab checked in light and dark on a phone-sized emulator (1220 × 2712, 520 dpi).

## Similar projects

- [Operit AI](https://github.com/AAswordman/Operit): a large, full-featured Android agent with local or cloud models, Shizuku, root and MCP.
- [PokeClaw](https://github.com/agents-io/PokeClaw): Gemma 4 on LiteRT-LM controlling the phone, with optional cloud models.

This project is smaller on purpose. It's offline only (there is no cloud code at all), everything it does is visible, the shell has a policy in code, and its tools are tuned and tested for small models.

## Roadmap

2. **Messages:** reply through WhatsApp's notification with the screen off
3. **Pictures:** "what's on my screen?" with Gemma 4's image reader
4. **Plug and play:** a quick tool test after loading a brain, models from a Hugging Face link, an image model, and Tasker/Locale plugins as a primitive
5. **Memory:** search by meaning, a screen to see and edit what it remembers, saved chats
6. **Polish:** a clearer interface, shorter tool output, a small "core" download without voice
7. **Release:** a signed APK on GitHub Releases

## Credits and licences

- [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT), [KleidiAI](https://github.com/ARM-software/kleidiai) (Arm), [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0), [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (MIT), Jetpack Compose (Apache-2.0), Apache Commons Compress (Apache-2.0).
- Models are not bundled. Gemma 4 is released by Google under Apache-2.0. Each voice model keeps its own licence; check it before any commercial use.

## License

[MIT](LICENSE) © 2026 Dilipkumar R
