#!/usr/bin/env bash
# ENV-004: request, command and DTO shapes all carry title and description today. One quick command.
# Runs against $PA_BASE_TREE (a throwaway worktree of the checkout's HEAD). Exit 0 = claim holds.
set -u
cd "$PA_BASE_TREE"
rg -n "record LinkRequest|record NewLinkCommand|type CreateLinkDTO" \
  src/main/java/it/robfrank/linklift/adapter/in/web/NewLinkController.java \
  src/main/java/it/robfrank/linklift/application/port/in/NewLinkCommand.java \
  webapp/src/domain/models/Link.ts
