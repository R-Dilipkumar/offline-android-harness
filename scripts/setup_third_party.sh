#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

llama_tag=b12020
llama_commit=0ec4027a2a0183de87c007069adddc06e665f7de
kleidi_tag=v1.32.0
kleidi_md5=05f1953428ffe8e8c7f585dc6d508887
sherpa_version=2.0.1
sherpa_sha256=a8d09d1d32f3eb8520482c6d3d43fae674681c5b050385967c70a3c2c9bf0ee7

if [ ! -d third_party/llama.cpp ]; then
  git clone --depth 1 --branch "$llama_tag" https://github.com/ggml-org/llama.cpp third_party/llama.cpp
fi
actual_commit=$(git -C third_party/llama.cpp rev-parse HEAD)
if [ "$actual_commit" != "$llama_commit" ]; then
  echo "third_party/llama.cpp is at $actual_commit, but the app needs $llama_tag ($llama_commit)" >&2
  exit 1
fi

kleidi_dir="third_party/kleidiai/kleidiai-$kleidi_tag"
if [ ! -d "$kleidi_dir" ]; then
  tmp=$(mktemp -d)
  archive="$tmp/kleidiai.tar.gz"
  curl -fL -o "$archive" "https://github.com/ARM-software/kleidiai/releases/download/$kleidi_tag/kleidiai-$kleidi_tag-src.tar.gz"
  echo "$kleidi_md5  $archive" | md5sum -c -
  mkdir "$tmp/src"
  tar -xzf "$archive" -C "$tmp/src"
  shopt -s nullglob
  entries=("$tmp"/src/*)
  if [ ${#entries[@]} -eq 1 ] && [ -d "${entries[0]}" ]; then source_dir="${entries[0]}"; else source_dir="$tmp/src"; fi
  mkdir -p third_party/kleidiai
  mv "$source_dir" "$kleidi_dir"
  rm -rf "$tmp"
fi

aar="app/libs/sherpa-onnx-$sherpa_version.aar"
if [ ! -f "$aar" ]; then
  mkdir -p app/libs
  curl -fL -o "$aar.part" "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpa_version/sherpa-onnx-$sherpa_version.aar"
  echo "$sherpa_sha256  $aar.part" | sha256sum -c -
  mv "$aar.part" "$aar"
fi

echo "Ready: third_party/llama.cpp ($llama_tag), $kleidi_dir, $aar"
