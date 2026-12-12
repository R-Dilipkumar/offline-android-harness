# Rodeai

<img src="docs/logo.png" alt="Rodeai logo: a phone inside a horseshoe" width="96">

**A private AI assistant that runs on your Android phone and uses it for you.**

Say "turn on the flashlight", "call mom" or "how much battery is left?". Rodeai works out which tool to use and does it. The AI model runs on the phone itself, so it works offline, needs no account, and nothing you say leaves your device.

[![Download](https://img.shields.io/github/v/release/R-Dilipkumar/offline-android-harness?label=download&color=1E7A4C)](https://github.com/R-Dilipkumar/offline-android-harness/releases/latest)
![License: MIT](https://img.shields.io/badge/license-MIT-blue)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
![Runs offline](https://img.shields.io/badge/runs-100%25%20offline-1E7A4C)
![llama.cpp](https://img.shields.io/badge/llama.cpp-b12020-black)

<p>
  <img src="docs/screenshots/v0.2/chat.png" alt="The chat: turning the flashlight on and off, and reading the battery, each in one step" width="250">
  <img src="docs/screenshots/v0.2/recall.png" alt="In a new chat it searches saved chats and recalls an earlier battery question" width="250">
  <img src="docs/screenshots/v0.2/tools.png" alt="The Tools tab: what the app can reach on this phone, and tools the chat made" width="250">
</p>

## Why try it

- **Private.** The model runs on your phone. No cloud, no account, no tracking. The internet is used only to download the model.
- **It does things.** It opens apps, dials, writes messages, reads contacts and your calendar, controls music and the flashlight, and can tap and type in other apps.
- **It learns new jobs.** Ask for something it has no tool for, like "call mom". It finds the right app, looks up the number, tries it, and saves the way as a new tool. Next time it's one step.
- **You see everything.** Every step shows under the reply, and the Log (in Tools) keeps every action with before and after.
- **Safe by default.** Risky steps ask you first. Some things never run, whatever anyone says.
- **Free and open source.** MIT licence. Kotlin and llama.cpp.

*Rodeai* ("ro-day-eye") is rodeo + AI: you hold the reins, a local model rides your phone.

## Get started

1. **Install:** download `Rodeai-v0.2.0.apk` from [Releases](https://github.com/R-Dilipkumar/offline-android-harness/releases/latest) and open it. Android will ask you to allow installs from your browser or file app.
2. **Get the model:** tap **Get the model** in the chat (or Settings › Models) and tap **Download** on Gemma 4 E4B (about 4.6 GB, Wi-Fi recommended). Or add your own `.gguf` file.
3. **Ask:** type "turn on the flashlight" in **Chat**.

Optional, when you want more:
- **Screen control** (Settings): lets it read the screen and tap and type in other apps, plus a floating chat bubble.
- **[Shizuku](https://github.com/RikkaApps/Shizuku)** (Settings): adb-level access with no root, for the shell tool.

**You'll need** an Android 12+ phone with an arm64 chip and about 8 GB of memory or more (the model uses about 6 GB while loaded).

## How it looks

<p>
  <img src="docs/screenshots/v0.2/settings.png" alt="Settings: Models at the top, then six themes and a text size" width="250">
  <img src="docs/screenshots/v0.2/models.png" alt="Models, opened from Settings: the model in use, add your own GGUF, and the one-tap download" width="250">
  <img src="docs/screenshots/v0.2/log.png" alt="The Log, opened from Tools: every request and tool call with what it was given and what came back" width="250">
</p>

**Six themes,** each with its own colours and font. Terminal is the default.

<img src="docs/screenshots/v0.2/themes.png" alt="The chat in all six themes: Terminal, GitHub Light, Catppuccin Latte, Dracula, Tokyo Night and Gruvbox" width="760">

Terminal (JetBrains Mono), GitHub Light, Catppuccin Latte, Dracula, Tokyo Night and Gruvbox. The palettes come from those popular editor themes.

## What it can do

**Out of the box (no special permission):** open apps, links, web searches, maps and settings pages; dial a number or open a text message with the words filled in; send text to apps that accept it (like adding a note to Keep); tell the time and phone status (battery, internet, Wi-Fi, Bluetooth…); change the volume, control music, switch the flashlight; remember facts about you, and recall earlier chats.

**With a permission Android asks for once:** find people in your contacts, read your calendar, read and write your files.

**With screen control:** read what's on screen, tap, type and scroll in any app, press back or home, open notifications.

**With Shizuku:** run Android shell commands, like switching Wi-Fi or Do Not Disturb, or closing an app.

**What it can't do yet:**
- It doesn't send messages or place calls by itself: it opens the dialer or the message with everything filled in, and you tap.
- It doesn't see pictures. It reads the screen as text, which small models handle better.
- It isn't fast: simple requests take about 5 to 15 seconds; jobs in other apps take longer.
- Voice is experimental and English only.
- Small models (under about 2B) pick tools poorly. Gemma 4 E4B is the one tested.

## Every setting, explained

The app keeps its text short. **[The guide](docs/guide.md)** explains every tab and setting in full: what each switch does, how tools get made, what the Log keeps, the voice models, the memory note and the safety rules.

---

## For the curious: how it works

```
you ask ─▶ the model on the phone (llama.cpp) ─▶ tool call ─▶ the app runs it ─▶ result ─▶ model ─▶ reply
                     ▲                                                          │
                     └────────────────── up to 10 steps per request ────────────┘
```

- **The model:** [llama.cpp](https://github.com/ggml-org/llama.cpp) (b12020), built for Arm CPUs with KleidiAI, through a small JNI layer (`app/src/main/cpp`). The instructions are saved to disk after the first read, so later starts take about 10 seconds instead of minutes.
- **Ten built-in tools:** `find_app`, `look_inside` (reads an app's manifest to see what it accepts from other apps), `do` (opens and sends things), `read_data` (contacts, calendar, any `content://`), `screen`, `phone_button`, `phone`, `files`, `notes` and `save_tool`, plus `shell` when switched on. Everything else is a saved tool built from these. [The guide](docs/guide.md#built-in-tools) lists what each does.
- **Tools the chat makes:** a saved tool is steps in order with `{blanks}`, like `read_data what=contacts find={name}` then `do action=dial target=tel:{step1}`. The chat can only save steps that already worked in the same chat, and a new tool asks you the first time it runs.
- **Any GGUF model:** Gemma 4 uses a hand-written prompt format whose instructions can be saved between starts. Other models (Qwen, Llama, Mistral, Phi…) are spoken to through their own chat template.
- **The screen as text:** the accessibility service turns the screen into a short numbered list ("3. button SAVE"); the model taps by number.
- **Fixes for small-model habits:** if the model writes a tool call as plain text, only promises to act ("I will…"), or says it can't do something a tool covers, the app asks again with the call already started.
- **Short memory:** only the newest reply keeps full tool results; older steps shrink to one line, so long chats stay fast.

### Speed

Measured on a POCO X7 Pro (Dimensity 8400, 12 GB) with Gemma 4 E4B:

| When | How long |
|---|---|
| Opening the app | about 10 s to load the model |
| First start after an update | about 2 minutes to read the instructions again |
| A one-step request (flashlight, battery) | about 5 to 15 s |
| Coming back after other apps | Xiaomi phones close the app, so it loads again (about 10 s), unless *Keep the model ready* is on |

### Tested so far

- **Phone:** POCO X7 Pro (Android 16, HyperOS 3). Flashlight on and off, battery, finding apps, recalling an earlier chat in a new one, the new screens and themes, in the debug build. Earlier versions also tested screen control, Shizuku, the shell, files, links, dialing and messages on this phone.
- **PC tool test** (Gemma 4 E4B, 56 one-line requests): 91% right with 10 tools and 2,452 tokens of instructions (the old 35-tool version scored the same with 4,034 tokens). Multi-step jobs on a made-up phone: 7 of 9, including "call mom" (looked up the number, dialed, saved `call_contact`).
- **Unit tests:** 199 pass.
- **Not tested yet:** "call mom" end to end on the phone; lock screen and screenshot buttons; phones other than Xiaomi.

### Privacy

- Runs offline. The only network use is downloading a model or voice part from Hugging Face or GitHub, when you tap Download. A web search you ask for opens in your browser.
- No accounts, no analytics, no ads.
- The memory note and saved chats are plain Markdown files in the app's own folder on the phone. Turn off *Save chats* in Settings to keep chats only in memory.

## Build from source

Needs Android Studio (or the SDK command-line tools), JDK 17, Android SDK 36, NDK `30.0.16248370` and CMake `4.1.2`.

```bash
git clone https://github.com/R-Dilipkumar/offline-android-harness
cd offline-android-harness
bash scripts/setup_third_party.sh    # llama.cpp b12020, KleidiAI, sherpa-onnx (checked)
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest          # unit tests
```

- Phone builds are arm64 only. For an x86_64 emulator, add `-Pcompanion.abis=x86_64`.
- **Tool test on a PC:** start `llama-server -m <gguf> -c 8192 --port 8089 --jinja --reasoning off`, then run `AGENT_EVAL_URL=http://127.0.0.1:8089 ./gradlew testDebugUnitTest --tests "*AgentToolChoiceEval*" --rerun`. Add `AGENT_EVAL_THINK=1` to test with thinking on. Reports go to `bench/results/`.
- Debug builds have an adb-only test hook, for example: `adb shell "am broadcast -a io.github.rdilipkumar.companion.TEST -p io.github.rdilipkumar.companion --es prompt 'turn on the flashlight'"`.
- Release builds are signed from a `keystore.properties` you provide (not in git); without it they fall back to the debug key.

## Similar projects

- [Operit AI](https://github.com/AAswordman/Operit): a large Android agent with local or cloud models, Shizuku, root and MCP.
- [PokeClaw](https://github.com/agents-io/PokeClaw): Gemma 4 on LiteRT-LM controlling the phone, with optional cloud models.

Rodeai is smaller on purpose: offline only (no cloud code at all), everything visible, a shell policy in code, and tools tuned for small models.

## Credits and licences

- [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT), [KleidiAI](https://github.com/ARM-software/kleidiai) (Apache-2.0), [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0), [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (MIT), Jetpack Compose (Apache-2.0), Apache Commons Compress (Apache-2.0).
- Fonts (SIL Open Font License): JetBrains Mono, Inter, Space Grotesk, Fraunces, Atkinson Hyperlegible; see [docs/fonts.md](docs/fonts.md). Theme palettes from GitHub Primer, Catppuccin, Dracula, Tokyo Night and Gruvbox (MIT).
- Models are not bundled. Gemma 4 is released by Google under Apache-2.0. Each voice model keeps its own licence.

## License

[MIT](LICENSE) © 2026 Dilipkumar R
