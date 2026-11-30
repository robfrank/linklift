#!/usr/bin/env bash
# ENV-001: both initial add and refresh reach the same download method. One quick command, no polling.
# Runs against $PA_BASE_TREE (a throwaway worktree of the checkout's HEAD). Exit 0 = claim holds.
set -u
cd "$PA_BASE_TREE"
rg -n "downloadContentAsync" \
  src/main/java/it/robfrank/linklift/Application.java \
  src/main/java/it/robfrank/linklift/application/domain/service/DownloadContentService.java
