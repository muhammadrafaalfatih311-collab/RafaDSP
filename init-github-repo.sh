#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  git init -b main
fi

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  username=$(gh api user -q .login)
  printf 'Nama repositori [rafa-audio-dsp]: '
  IFS= read -r repo_name
  repo_name=${repo_name:-rafa-audio-dsp}
  printf 'Visibilitas (public/private) [private]: '
  IFS= read -r visibility
  visibility=${visibility:-private}
  case "$visibility" in
    public) visibility_flag=--public ;;
    private) visibility_flag=--private ;;
    *) echo "Visibilitas harus public atau private." >&2; exit 1 ;;
  esac

  REPO_OWNER="$username" REPO_NAME="$repo_name" python3 - <<'PY'
import os
from pathlib import Path

readme = Path("README.md")
text = readme.read_text()
text = text.replace("<GITHUB_USER>", os.environ["REPO_OWNER"])
text = text.replace("<REPO_NAME>", os.environ["REPO_NAME"])
readme.write_text(text)
PY

  git add .
  if ! git diff --cached --quiet || ! git rev-parse --verify HEAD >/dev/null 2>&1; then
    git commit -m "Initial commit: RAFA AUDIO DSP"
  fi
  gh repo create "$repo_name" "$visibility_flag" --source=. --remote=origin --push
else
  git add .
  if ! git diff --cached --quiet || ! git rev-parse --verify HEAD >/dev/null 2>&1; then
    git commit -m "Initial commit: RAFA AUDIO DSP"
  fi
  echo "GitHub CLI (gh) belum terpasang atau belum login; repositori lokal disiapkan."
  echo "Buat repositori GitHub, lalu jalankan:"
  echo "  git remote add origin <URL>"
  echo "  git add . && git commit -m \"Initial commit: RAFA AUDIO DSP\""
  echo "  git push -u origin main"
fi
