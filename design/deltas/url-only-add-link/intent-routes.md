# Intent routes

## O1: A person adding a link enters only the URL.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| O1.1 | changes baseline RQ-030: PUT /api/v1/link accepts {url} only and a new Link starts with null title/description instead of copying supplied values (NewLinkController.LinkRequest at line 34, NewLinkCommand, NewLinkService lines 53-64) — a body that still carries title/description no longer stores them on the Link | intent | The endpoint stores a Link whose `title`/`description` are null even when the body supplies them; the command carries no title/description. | `RQ-030` | `T-O1-1` |
| O1.2 | changes baseline RQ-561: the /add form shows only the URL field — the Title and Description TextFields in AddLink.tsx lines 89-115 and the helper sentence that mentions them ('provide a descriptive title and description', line 71) are removed; the URL-required and absolute-URL checks stay | intent | The form renders one `URL` field and no Title/Description field or helper sentence; the two URL checks still fire. | `RQ-UOAL-002` | `T-O1-2` |
| O1.3 | changes baseline RQ-562: a valid submission sends {url} only — FormData in AddLink.tsx (lines 4-21), AddLinkPage.handleSubmit (line 20) and CreateLinkDTO (webapp/src/domain/models/Link.ts line 14, currently Omit<Link,'id'/'readStatus'/'archived'/'favorited'>, which still carries title/description) no longer carry title or description | intent | The PUT body is exactly `{url}` from form state through DTO, use case and repository. | `RQ-UOAL-003` | `T-O1-3` |
| O1.4 | Validation and error paths stay as they are: required/absolute-URL checks (RQ-031, RQ-032, RQ-561), duplicate 409 and notification order (RQ-033, RQ-564) and the 1500 ms navigate on success (RQ-563) are unchanged — only the two removed fields differ | intent | Every validation, conflict, notification and navigation outcome stays byte-for-byte in behavior; no new error state appears. | `RQ-030`, `RQ-UOAL-002`, `RQ-UOAL-003` | `T-O1-4` |

## O2: After the existing background download, the Link holds the page's title (metadata or `<title>`) and a short description:

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| O2.1 | Title written back onto the Link from the already-extracted RQ-054 chain (og:title, else twitter:title, else article:title, else <title>), after a successful download; when extraction fails the RQ-054 pipeline step 4 logs and continues, so Link.title stays null and graph/QA fall back to the URL (RQ-045, AskQuestionService line 77) | intent | The extracted `title` value is persisted on the Link after success and remains null when extraction fails. | `RQ-UOAL-001` | `T-O2-1` |
| O2.2 | Description written back from the RQ-054 meta-description chain (og:description, else twitter:description, else meta[name=description]), else the first ~200 characters of extracted main text (textContent already held at DownloadContentService lines 112-119); the ~200-character cap is a stated narrowing condition and RQ-055's 500-character summary is NOT the source (D3) | intent | Persisted description is the meta description when present, otherwise at most [[F-UOAL-desc-fallback-chars]] characters of already-held main text, never the RQ-055 summary. | `RQ-UOAL-001` | `T-O2-2` |
| O2.3 | Content keeps its shape and its own copies: extractedTitle, extractedDescription and summary remain on the Content record (RQ-053, RQ-054, RQ-055, RQ-064) unchanged — the write-back copies the values onto the Link, it does not add fields or change the RQ-063/RQ-064 JSON shapes (no schema change, out of scope) | intent | Content keeps its own three values and both JSON field sets stay exactly as RQ-063/RQ-064 declare. | `RQ-UOAL-001` | `T-O2-3` |
| O2.4 | Where the write-back lands: either extend the existing step-5 in-memory update (DownloadContentService lines 137-156, which calls UpdateLinkPort.updateLink — the port already writes title and description — but only runs when extracted URLs are non-empty and currently copies the OLD title/description), or add a separate update after saveContent/ContentDownloadCompletedEvent (step 7), so that a page with no linksTo edges still gets its metadata | intent | A page with an empty extracted-URL list still receives the stored title/description; the step-5 linksTo behavior is untouched. | `RQ-UOAL-001` | `T-O2-4` |
| O2.5 | Write-back timing: the update happens on the background download's completion threads (NF-004), after a successful download, never before the 201 — the LinkCreatedEvent still starts the download before the response (RQ-034, RQ-030) | intent | Write-back runs only on the completion path after content is saved and never on the request thread. | `RQ-UOAL-001`, `RQ-030` | `T-O3-1` |
| O2.6 | A failed download writes nothing back: RQ-058 path (handleDownloadFailure, lines 259-276) still publishes ContentDownloadFailedEvent and saves a FAILED Content record; Link.title/description stay null and list/graph/QA continue to show the URL | intent | The failure path publishes the same event and FAILED record and never writes title/description. | `RQ-UOAL-001` | `T-O2-6` |
| O2.7 | excluded: regenerate or overwrite title/description on content refresh (RQ-060) — a write-back placed in the shared DownloadContentService pipeline would also fire for refreshContent, but the intent lists 'regenerating metadata on refresh' as out of scope | intent | EXCLUDED: Out of scope; refresh must not change stored metadata, so the write-back must be scoped to the initial add download. | - | - |
| O2.8 | excluded: change the RQ-054 extraction chain or use RQ-055's 500-character summary as the Link description — RQ-054 and RQ-055 are relied on unchanged (D2 footprint, D3 decision) | intent | EXCLUDED: D3 rejected the 500-character summary and the empty description; extraction rules stay as built. | - | - |

## O3: `PUT /api/v1/link` still answers 201 before extraction finishes. Done means: `/add` has only a URL field and sends `{url}`; a successful download updates the stored Link's title/description; a page without a meta description gets the ~200-character fallback; list, graph and QA behaviour is unchanged.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| O3.1 | 201-before-extraction ordering stays: PUT /api/v1/link still answers 201 with {link, status:'Link received'} and LinkCreatedEvent still starts the download before the response is sent (RQ-030, RQ-034) | intent | The 201 response precedes any extraction and any write-back; refresh cannot trigger the write-back. | `RQ-030`, `RQ-UOAL-001` | `T-O3-1` |
| O3.2 | 'list, graph and QA behaviour unchanged' — one datum (the link's displayed title/description) surfaced in every place: list cards show link.title and link.description (webapp LinkList.tsx lines 170, 186) from the Link JSON fields (RQ-063, RQ-035-RQ-039, ArcadeLinkRepository list projection), graph labels show title or fallback URL (RQ-045, ArcadeLinkRepository line 725), QA sources show title or fallback URL (AskQuestionService line 77, AnswerSource.title, RQ-080-RQ-083); the field shapes stay and graph/QA keep their fallback rules; list cards render the stored fields verbatim with no fallback selector; only the stored values change from URL copies to extracted text | intent | Each surface reads the same stored fields under its baseline rule and baseline JSON shape; list cards render `title`/`description` verbatim with no fallback selector, graph labels and QA sources keep their `title`-or-URL fallback rule; only the stored values differ. | `RQ-UOAL-001`, `RQ-063` | `T-O3-2` |
| O3.3 | No automatic UI refresh after add (D4): addLink does not reload the list (linkSlice.ts line 52 is already commented out) and HomePage fetches once on its mount/effect dependencies (HomePage.tsx useEffect at line 59), with the RQ-563 delayed navigate unchanged — the user reloads to see the extracted metadata | intent | `addLink` issues no list re-fetch and the delayed navigation stays as RQ-563 specifies. | `RQ-UOAL-003` | `T-O3-3` |
| O3.4 | excluded: synchronous extraction before the 201 so the response itself carries the title/description — an alternative the async pipeline (RQ-034, NF-004) opens but the intent rules out | intent | EXCLUDED: Explicitly out of scope; would delay the 201 past extraction and break RQ-030/RQ-034. | - | - |
| O3.5 | excluded: a one-shot delayed refresh or polling after add so the new metadata appears without a reload — a UI alternative the store's commented-out fetchLinks (linkSlice.ts line 52) leaves open | intent | EXCLUDED: D4 rejected both a delayed refresh and polling; adds traffic and UI state, the user reloads instead. | - | - |

## C1: No new dependency or service — the text is already extracted by RQ-054 and the fallback uses main text already held.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| C1.1 | No new dependency or service: the title/description fallback reuses main text already extracted and held by the pipeline (metadata.textContent()/downloadedContent.textContent() at DownloadContentService lines 112-119, RQ-054 text, RQ-055 summary input) and the write-back uses the existing UpdateLinkPort/SaveLinkPort — no new HTTP fetch, no new Ollama/embedding call and no newly introduced service beyond the declared rules | intent | No new HTTP/Ollama call, no new module and no new dependency is introduced by the write-back or the form change. | `RQ-UOAL-001`, `RQ-UOAL-003` | `T-C1-1` |

## C2: Every changed production file arrives with tests: Javalin-level endpoint test, a focused write-back test, and React Testing Library with MSW for the form.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| C2.1 | 'Every changed production file arrives with tests' — one datum, the changed production files, all listed here with their test mapping: backend NewLinkController.java (loopback/Javalin endpoint test, as NewLinkControllerTest.java already does via LoopbackJavalin), backend NewLinkService.java + NewLinkCommand.java (command no longer carries title/description), backend DownloadContentService.java (focused write-back test, as DownloadContentServiceTest.java already exists), webapp AddLink.tsx and AddLinkPage.tsx, webapp linkSlice.ts, webapp domain/models/Link.ts (CreateLinkDTO — type-only, no runtime lines), webapp ApiLinkRepository.ts and AddLinkUseCase.ts (React Testing Library with MSW for the form); baseline test conventions (LoopbackJavalin, ArcadeDbTestBase, RTL+MSW) already support all three named test kinds | intent | The three named test kinds cover every changed production file with runtime lines, using the baseline LoopbackJavalin and RTL+MSW conventions; `Link.ts` is a type-only `CreateLinkDTO` narrowing with no runtime lines, gated by `T-O1-3`'s request-body assertion rather than a coverage line. | `RQ-UOAL-001`, `RQ-030`, `RQ-UOAL-002`, `RQ-UOAL-003` | `T-C2-1` |

## D1: The Add Link form takes only a URL; LinkLift extracts the title and short description from the content — asking for title and description rejected.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D1.1 | The form surface (add link entry point) asks for a URL only, and the extracted values reach the Link through the download pipeline rather than through user input | intent | No title/description input is offered; extraction happens after the 201 and writes the Link. | `RQ-UOAL-002`, `RQ-UOAL-001` | `T-O1-2`, `T-O2-1` |

## D2: Footprint as proposed: modify RQ-030/RQ-561/RQ-562, add RQ-502, rely on RQ-034/RQ-041/RQ-050/RQ-053/RQ-054/RQ-063/RQ-064, remove none — a wider footprint rejected.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D2.1 | Relied-on behaviours (download, extraction, Content/Link JSON shapes, PATCH) keep their contracts while the write-back only copies values | intent | No relied-on behaviour changes; write-back adds no field and no new extraction. | `RQ-UOAL-001`, `RQ-030` | `T-O2-3`, `T-O3-2` |

## D3: Description is the extracted meta description, else the first ~200 characters of extracted main text — RQ-055's 500-character summary and an empty description rejected.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D3.1 | Description source selection when meta description exists and when it is absent | intent | Meta description wins; otherwise the already-held text is truncated to `[[F-UOAL-desc-fallback-chars]]`; the RQ-055 summary and null are never used. | `RQ-UOAL-001` | `T-O2-2` |

## D4: No automatic UI refresh after add; the user reloads — a one-shot delayed refresh and polling rejected.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D4.1 | The add action's completion path | intent | `addLink` issues no list re-fetch and no polling or delayed refresh is added. | `RQ-UOAL-003` | `T-O3-3` |

## D5: Light lane — full lane rejected: one behaviour, three modified and one added requirement.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D5.1 | Process decision on review depth; no runtime behaviour to carry | intent | EXCLUDED: lane choice is a review-process decision and opens no distinct runtime route. | - | - |

## D6: Developer rules `java-developer` and `typescript-developer`, standards `CLAUDE.md` and `webapp/CLAUDE.md` — no rules or standards rejected.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D6.1 | Process decision selecting the readiness lens; conformance is checked by the rules' own gates | intent | EXCLUDED: readiness-lens selection has no distinct runtime route; its gates are covered by `C3`. | - | - |

## D7: Model pin `opencode/hy4-flash-free` — no model rejected: candidates returned none and `open` requires a pin.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| D7.1 | Authoring-environment pin; no runtime behaviour | intent | EXCLUDED: model pin affects authoring only and opens no runtime route. | - | - |

## C3: Gates are the declared developer rules.

| route id | route | source | must | carried_by | gated_by |
| --- | --- | --- | --- | --- | --- |
| C3.1 | Verification of every changed production file through the two declared rules' test gates | intent | Both rules' `test` gates cover all changed production files with the three named test kinds. | `RQ-030`, `RQ-UOAL-001`, `RQ-UOAL-002`, `RQ-UOAL-003` | `T-C2-1` |
