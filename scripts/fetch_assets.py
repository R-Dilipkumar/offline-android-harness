"""Download every Hugging Face file the project needs, in one go, while internet is cheap.

Each file goes to <name>.part, is checked against the size (and SHA-256 for LFS
files) that Hugging Face lists, then renamed into place. Finished files are
skipped on a rerun, and unfinished ones resume. Writes downloads/MANIFEST-hf-<group>.md.
Usage: python scripts/fetch_assets.py <group>   (groups: now, later-llm, later-small)
"""
import fnmatch
import hashlib
import json
import subprocess
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# (repo type, repo, path patterns, destination folder, licence note)
GROUPS = {
    # Needed in Phase 0/1.
    "now": [
        ("model", "ggml-org/embeddinggemma-300M-qat-q4_0-GGUF", ["*.gguf"], "models/embed", "Gemma terms"),
        ("model", "ggml-org/embeddinggemma-300m-qat-q8_0-GGUF", ["*.gguf"], "models/embed", "Gemma terms"),
    ],
    # Abliterated QAT weights at full precision: we quantize them to Q4_0 ourselves.
    "later-llm": [
        ("model", "huihui-ai/Huihui-gemma-4-E4B-it-qat-q4_0-unquantized-abliterated-GGUF",
         ["*-bf16.gguf", "mtp-ggml-model-bf16.gguf", "README.md"], "downloads/later/llm", "Apache-2.0 (Gemma 4)"),
        ("model", "huihui-ai/Huihui-gemma-4-E2B-it-qat-q4_0-unquantized-abliterated-GGUF",
         ["*-bf16.gguf", "mtp-ggml-model-bf16.gguf", "README.md"], "downloads/later/llm", "Apache-2.0 (Gemma 4)"),
    ],
    # Voices for moods, training data, and the base model's tokenizer/template.
    "later-small": [
        ("model", "huihui-ai/Huihui-gemma-4-E4B-it-abliterated",
         ["README.md", "chat_template.jinja", "config.json", "generation_config.json", "tokenizer.json",
          "tokenizer_config.json", "processor_config.json"], "downloads/later/training/base-config", "Apache-2.0"),
        ("dataset", "google/Synthetic-Persona-Chat", ["*"], "downloads/later/datasets", "CC-BY-4.0"),
        ("dataset", "NousResearch/hermes-function-calling-v1", ["*"], "downloads/later/datasets", "Apache-2.0"),
        ("dataset", "hieunguyenminh/roleplay", ["*"], "downloads/later/datasets", "CC-BY-4.0"),
        ("dataset", "agentlans/practical-dreamer-RPGPT_PublicDomain", ["*"], "downloads/later/datasets", "MIT"),
        ("model", "kyutai/tts-voices", ["README.md", "expresso/*.wav", "alba-mackenna/*.wav", "voice-zero/*.wav",
                                         "voice-donations/*.wav", "ears/p003/*.wav", "ears/p031/*.wav"],
         "downloads/later/voices", "per folder: expresso/ears CC-BY-NC-4.0, alba CC-BY-4.0, donations/voice-zero CC0"),
    ],
}


def api(url: str, attempts: int = 6):
    """Returns (json, next_page_url or None)."""
    # The mobile connection drops now and then: retry with a growing pause, then fail loudly.
    for attempt in range(1, attempts + 1):
        try:
            with urllib.request.urlopen(url, timeout=60) as resp:
                link = resp.headers.get("Link", "")
                next_url = link[link.find("<") + 1:link.find(">")] if 'rel="next"' in link else None
                return json.load(resp), next_url
        except OSError as err:
            if attempt == attempts:
                raise SystemExit(f"API call failed after {attempts} tries: {url}: {err}")
            print(f"retry {attempt} for {url}: {err}", flush=True)
            time.sleep(5 * attempt)


def list_files(kind: str, repo: str) -> list[dict]:
    base = "datasets/" if kind == "dataset" else "models/"
    url, files = f"https://huggingface.co/api/{base}{repo}/tree/main?recursive=true", []
    while url:  # big repos come back in pages
        page, url = api(url)
        files += [f for f in page if f["type"] == "file"]
    return files


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(8 * 1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def fetch(kind: str, repo: str, meta: dict, dest_root: Path) -> Path:
    final = dest_root / repo.split("/")[-1] / meta["path"]
    if final.exists() and final.stat().st_size == meta["size"]:
        return final
    final.parent.mkdir(parents=True, exist_ok=True)
    part = final.with_name(final.name + ".part")
    prefix = "datasets/" if kind == "dataset" else ""
    url = f"https://huggingface.co/{prefix}{repo}/resolve/main/{urllib.parse.quote(meta['path'])}"
    subprocess.run(["curl", "-L", "--fail", "-C", "-", "-s", "-S", "--connect-timeout", "30",
                    "--retry", "10", "--retry-all-errors", "--retry-delay", "5", "-o", str(part), url], check=True)
    if part.stat().st_size != meta["size"]:
        raise SystemExit(f"{meta['path']}: size {part.stat().st_size} != expected {meta['size']}")
    expected_sha = meta.get("lfs", {}).get("oid")
    if expected_sha and sha256_of(part) != expected_sha:
        raise SystemExit(f"{meta['path']}: sha256 mismatch")
    part.replace(final)
    return final


def main() -> None:
    group = sys.argv[1]
    rows = []
    for kind, repo, patterns, dest, licence in GROUPS[group]:
        files = [f for f in list_files(kind, repo) if any(fnmatch.fnmatch(f["path"], p) for p in patterns)]
        if not files:
            raise SystemExit(f"{repo}: no files match {patterns}")
        total = sum(f["size"] for f in files)
        print(f"{repo}: {len(files)} files, {total / 1e9:.2f} GB", flush=True)
        for meta in files:
            fetch(kind, repo, meta, ROOT / dest)
        rows.append(f"| {kind} | `{repo}` | {len(files)} | {total / 1e9:.2f} GB | `{dest}/{repo.split('/')[-1]}` | {licence} |")
        print(f"ok {repo}", flush=True)
    manifest = ROOT / "downloads" / f"MANIFEST-hf-{group}.md"
    manifest.parent.mkdir(exist_ok=True)
    manifest.write_text("| Type | Repo | Files | Size | Saved in | Licence |\n|---|---|---|---|---|---|\n"
                        + "\n".join(rows) + "\n", encoding="utf-8")
    print(f"all {group} files verified")


if __name__ == "__main__":
    main()
