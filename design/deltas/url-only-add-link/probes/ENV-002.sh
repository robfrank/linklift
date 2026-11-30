#!/usr/bin/env bash
# ENV-002: updateLink persists title and description. One quick command, no polling.
# Runs against $PA_BASE_TREE (a throwaway worktree of the checkout's HEAD). Exit 0 = claim holds.
set -u
cd "$PA_BASE_TREE"
rg -n -A14 "UPDATE Link SET" \
  src/main/java/it/robfrank/linklift/adapter/out/persistence/ArcadeLinkRepository.java
