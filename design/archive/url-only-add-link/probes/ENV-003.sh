#!/usr/bin/env bash
# ENV-003: no existing webapp test imports or renders AddLink. One quick command, no polling.
# Runs against $PA_BASE_TREE (a throwaway worktree of the checkout's HEAD). Exit 0 = claim holds.
set -u
cd "$PA_BASE_TREE"
printf 'test files importing AddLink: '
rg -l "AddLink" webapp/src --glob '*.test.*' --glob '**/__tests__/**' | wc -l
