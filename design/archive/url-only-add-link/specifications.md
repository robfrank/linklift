# Delta Specifications: URL-only add link with extracted metadata

## URL-only add flow {#url-only-flow}

`NewLinkController` keeps its Javalin `bodyValidator` check on `url`. It keeps the `LinkRequest` record's `title` and `description` components so the default JavalinJackson mapper (no mapper override is declared in this repo) deserializes a body that still carries them to a 201, but it builds `NewLinkCommand` from `url` alone and copies neither value onto the Link (RQ-030, `T-O1-1`). `NewLinkCommand` narrows to `(url, userId)`; the three-argument compatibility constructor goes away because the controller is its only production caller and the sole other caller is a test that moves with it. `NewLinkService` keeps URL validation, the ownership check and the `LinkCreatedEvent` publication before it returns, but constructs the new `Link` with null `title` and null `description` (RQ-030).

## Write-back mechanism {#write-back}

`DownloadContentService` gains a private pipeline method taking the command and an `initialAdd` flag. The public `downloadContentAsync` (the `LinkCreatedEvent` listener) delegates with `initialAdd = true`; `refreshContent` delegates with `false`, so a refresh cannot overwrite stored metadata (RQ-UOAL-001). The existing extracted-URL update step is left exactly as it is, including its empty-list early return, so `linksTo` synchronization is untouched.

After `SaveContentPort.saveContent` returns a non-null Content, the flagged path loads the Link through `LoadLinksPort.getLinkById`, rebuilds it with only `title` and `description` replaced, and calls `UpdateLinkPort.updateLink` — the port already persists those two columns, so no persistence code or schema change is needed (RQ-UOAL-001). <!-- env: ENV-002 --> Both initial add and refresh reach the same pipeline method today, which is why the flag is injected at the entry points rather than inferred inside the pipeline. <!-- env: ENV-001 -->

Title comes from the `title` value on the already-built `ExtractedMetadata`; description comes from its `description` value when that is non-blank, otherwise from its `textContent`, falling back to the downloaded content's text, truncated to `[[F-UOAL-desc-fallback-chars]]` characters (RQ-UOAL-001, RQ-054). No new extraction, HTTP fetch or embedding call is introduced, and the RQ-055 summary is not a source. Content keeps its own `extractedTitle`, `extractedDescription` and `summary`; the Link and Content JSON component sets stay as RQ-063 and RQ-064 declare.

## Error and timing behavior {#error-timing}

The write-back sits on the HTTP client's completion continuation, after content is saved and before no response — the 201 was already sent by the request thread (RQ-030, RQ-UOAL-001). A download that reaches `handleDownloadFailure` skips the write-back entirely and keeps the RQ-058 failure event and FAILED Content path. A refresh takes the `false` branch and never calls `updateLink` for metadata. The webapp narrows `FormData` to `{url}`, `AddLinkPage.handleSubmit` to `{url: string}` and `CreateLinkDTO` to `Pick<Link, "url">`; `ApiLinkRepository`, `ILinkRepository`, `AddLinkUseCase` and `linkSlice` already accept `CreateLinkDTO` and need no signature edit (RQ-561, RQ-562).

This delta's footprint cannot cross into the `webapp/design/` root, so the override is carried by a companion change there: a companion `modify` on baseline RQ-561 (the `URL`, `Title` and `Description` fields) and RQ-562 (the `{url, title, description}` body), using the replacement text held in this delta's `## Modified` requirements (RQ-561, RQ-562); the same behaviour is stated here as added requirements RQ-UOAL-002/RQ-UOAL-003 gated by `T-O1-2`/`T-O1-3`. The commented-out list re-fetch and the mount-time list load stay as they are; the user reloads to see extracted metadata (RQ-562, RQ-563).

## New surface

- `DownloadContentService.downloadContentInternal(DownloadContentCommand, boolean)` — private pipeline method carrying the `initialAdd` flag (RQ-UOAL-001).
- `DownloadContentService.writeBackMetadata(String, String, String)` — private helper that persists the two Link fields (RQ-UOAL-001).
- `DownloadContentService.MAX_LINK_DESCRIPTION_LENGTH` — private constant for `[[F-UOAL-desc-fallback-chars]]` (RQ-UOAL-001).

## Test seams {#test-seams}

- `DownloadContentService` receives `ContentDownloaderPort`, `ContentExtractorPort`, `ContentSummarizerPort`, `SaveContentPort`, `LoadLinksPort`, `SaveLinkPort`, `UpdateLinkPort`, `EmbeddingGenerator`, `DomainEventPublisher` and `ExecutorService` as constructor initialisation parameters; tests replace the downloader, extractor, summarizer, saver, loader and updater with fakes and capture `updateLink` arguments.
- `NewLinkController` receives `NewLinkUseCase` as a constructor initialisation parameter; the loopback Javalin test supplies a fake and captures the `NewLinkCommand`.
- The webapp form test intercepts `PUT /api/v1/link` with an MSW handler and reads the captured request body.
- The existing `webapp/src/__tests__/App.test.js` renders the `/add` page and asserts the URL field, so it is in the form change's blast radius (RQ-561, RQ-562). No test imports the `AddLink` component by name, so its dedicated form tests are new files. <!-- env: ENV-003 -->
