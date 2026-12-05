"""Download Phase 0 test models from Hugging Face.

Each file goes to <name>.part, is checked against the size and SHA-256 that
Hugging Face lists for it, and only then renamed into place.
Usage: python bench/download_models.py <models_dir>
"""
import hashlib
import json
import subprocess
import sys
import urllib.request
from pathlib import Path

FILES = [
    ("ggml-org/gemma-4-E4B-it-GGUF", "gemma-4-E4B-it-Q4_0.gguf"),
    ("ggml-org/gemma-4-E4B-it-GGUF", "mtp-gemma-4-E4B-it-Q4_0.gguf"),
    ("unsloth/gemma-4-E4B-it-GGUF", "gemma-4-E4B-it-Q4_K_M.gguf"),
    ("unsloth/gemma-4-E2B-it-GGUF", "gemma-4-E2B-it-Q4_0.gguf"),
]


def listed_files(repo: str) -> dict:
    with urllib.request.urlopen(f"https://huggingface.co/api/models/{repo}/tree/main") as resp:
        return {f["path"]: f for f in json.load(resp)}


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(8 * 1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def main() -> None:
    models_dir = Path(sys.argv[1])
    models_dir.mkdir(parents=True, exist_ok=True)
    for repo, name in FILES:
        meta = listed_files(repo)[name]
        expected_size = meta["size"]
        expected_sha = meta["lfs"]["oid"]
        final = models_dir / repo.split("/")[0] / name
        final.parent.mkdir(exist_ok=True)
        if final.exists():
            print(f"skip {name}: already verified")
            continue
        part = final.with_suffix(final.suffix + ".part")
        url = f"https://huggingface.co/{repo}/resolve/main/{name}"
        print(f"downloading {name} ({expected_size / 1e9:.2f} GB)", flush=True)
        subprocess.run(["curl", "-L", "--fail", "-C", "-", "-s", "-S", "-o", str(part), url], check=True)
        actual_size = part.stat().st_size
        if actual_size != expected_size:
            raise SystemExit(f"{name}: size {actual_size} != expected {expected_size}")
        actual_sha = sha256_of(part)
        if actual_sha != expected_sha:
            raise SystemExit(f"{name}: sha256 {actual_sha} != expected {expected_sha}")
        part.rename(final)
        print(f"ok {name}", flush=True)
    print("all models verified")


if __name__ == "__main__":
    main()
