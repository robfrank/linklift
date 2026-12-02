package it.robfrank.linklift.application.port.in;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Command for adding a link. Title and description are intentionally absent: they are
 * filled in from extracted metadata after the initial background download (RQ-030, RQ-UOAL-001).
 */
public record NewLinkCommand(@NonNull String url, @Nullable String userId) {}
