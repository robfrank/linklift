# Delta Requirements: URL-only add link with extracted metadata

## Added

- **RQ-UOAL-002** The page `/add` shows `Add New Link` with a single `URL` field; there are no `Title` or `Description` fields and no sentence asking for a descriptive title and description. The URL is required (`URL is required`) and must parse as an absolute URL (`Please enter a valid URL`), and an invalid form sends nothing.
  - **Tags**: `links`
  - **Falsifier**: a form that hides the Title field but still renders the Description field passes a "no title" test — ruled out by `T-O1-2`.

- **RQ-UOAL-003** A valid submission sends `PUT /api/v1/link` with `{url}` only; while pending, the URL field and both buttons are disabled and the submit button reads `Adding...`.
  - **Tags**: `links`, `loading`
  - **Falsifier**: a submission that sends `{url, title: "", description: ""}` passes a "URL was sent" test — ruled out by `T-O1-3`.

- **RQ-UOAL-001** On a successful initial link-add download, the service copies onto the stored Link the title that RQ-054 already extracts and a short description: the meta-description value RQ-054 already extracts, or the first 200 characters of the main text the pipeline already holds when no meta description was extracted {#F-UOAL-desc-fallback-chars}. The write-back reuses `UpdateLinkPort.updateLink`, adds no field to the Link or Content JSON shapes (RQ-063, RQ-064), runs on the download's completion threads after content is saved, and leaves both Link fields null when the download fails (RQ-058). A refresh (RQ-060) never writes metadata back.
  - **Tags**: `links`, `content`, `events`
  - **Falsifier**: a write-back that stores null with no meta description, reads only `metadata.textContent()` when it is blank, or fires on refresh, passes a happy-path test — ruled out by `T-O2-2` (case c) and `T-O3-1`.

## Modified (overrides baseline)

- **RQ-030** `PUT /api/v1/link` (permission `CREATE_LINK`) accepts `{url}`; a body that also carries `title` or `description` does not store either value. `NewLinkController.LinkRequest` keeps its `title` and `description` components so the default JavalinJackson mapper (no mapper override is declared in this repo) deserializes such a body to a 201; the controller builds `NewLinkCommand` from `url` alone and copies neither value onto the Link (gated by `T-O1-1`). It stores a new link owned by the caller with null `title` and null `description` and answers 201 with `{link, status}` where `status` is `Link received`; the link has a new UUID `id`, `contentType` `text/html`, `readStatus` `UNREAD`, `archived` false, `favorited` false, empty `extractedUrls` and `extractedAt` set to the creation time. The URL checks of RQ-031/RQ-032, the duplicate conflict of RQ-033 and the `LinkCreatedEvent` dispatch before the response (RQ-034) remain in force. Post-download metadata is covered by RQ-UOAL-001. <!-- env: ENV-004 -->
  - **Tags**: `api`, `links`
  - **Falsifier**: a controller that keeps copying the body's title/description into its command passes a 201-response test — ruled out by `T-O1-1`.

- **RQ-561** The page `/add` shows `Add New Link` with a single `URL` field; there are no `Title` or `Description` fields and no sentence asking for a descriptive title and description. The URL is required (`URL is required`) and must parse as an absolute URL (`Please enter a valid URL`), and an invalid form sends nothing. This is the replacement text for the companion `modify` on webapp RQ-561 in the `webapp/design/` root; this delta's footprint cannot cross roots.
  - **Tags**: `links`
  - **Falsifier**: a form that hides the Title field but still renders Description passes a "no title" test — ruled out by `T-O1-2`.

- **RQ-562** A valid submission sends `PUT /api/v1/link` with `{url}` only; while pending, the URL field and both buttons are disabled and the submit button reads `Adding...`. This is the replacement text for the companion `modify` on webapp RQ-562 in the `webapp/design/` root; this delta's footprint cannot cross roots.
  - **Tags**: `links`, `loading`
  - **Falsifier**: a submission that sends `{url, title, description}` passes a "URL was sent" test — ruled out by `T-O1-3`.

## Removed

None.

## Assumes (read-only baseline dependencies)

- `RQ-031` required/absolute-URL validation on the request body — read-only dependency.
- `RQ-032` malformed-URL failure mapping — read-only dependency.
- `RQ-033` duplicate-URL conflict response — read-only dependency.
- `RQ-034` link ownership edge, Domain upsert and LinkCreatedEvent dispatch — read-only dependency.
- `RQ-041` PATCH title/description endpoint — read-only dependency.
- `RQ-050` HTTP GET content download with timeouts — read-only dependency.
- `RQ-053` successful-download Content record and HasContent edge — read-only dependency.
- `RQ-054` metadata extraction chain for title and description — read-only dependency.
- `RQ-055` the 500-character summary generation — read-only dependency.
- `RQ-058` failure path publishing ContentDownloadFailedEvent and saving a FAILED Content record — read-only dependency.
- `RQ-060` content refresh — read-only dependency.
- `RQ-063` Link JSON response field set — read-only dependency.
- `RQ-064` Content JSON response field set — read-only dependency.
