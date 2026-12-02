# URL-only add link with extracted metadata
<!-- intent: confirmed 2026-11-30 sha256:0df80641b87edabf -->

## Problem

The Add Link form asks for URL, title and description. In practice those fields are left blank or filled with the URL — this is what the deployed form sent in production — so saved links carry no useful metadata. The content pipeline already downloads the page and extracts a title and description, but stores them on Content, never on the Link. List cards, graph labels and QA sources therefore show a URL.

## Outcome

- A person adding a link enters only the URL.
- After the existing background download, the Link holds the page's title (metadata or `<title>`) and a short description: the extracted meta description, or the first ~200 characters of extracted main text when no meta description exists.
- `PUT /api/v1/link` still answers 201 before extraction finishes.

Done means: `/add` has only a URL field and sends `{url}`; a successful download updates the stored Link's title/description; a page without a meta description gets the ~200-character fallback; list, graph and QA behaviour is unchanged.

## Baseline and rules

Trunk `design/` and `webapp/design/`. Rules: `java-developer`, `typescript-developer` (both rule-check clean). Standards: `CLAUDE.md`, `webapp/CLAUDE.md`. Authored in the `design/` root; webapp requirement ids are cited because behaviour changes there too.

## Footprint

**Adds or changes:** `PUT /api/v1/link` accepts `{url}` only and a new Link starts with no title/description rather than URL copies (RQ-030, modify); a new requirement writes the extracted title and short description back onto the Link after a successful download (RQ-502, add); `/add` shows only a URL field and sends `{url}` (webapp RQ-561, RQ-562, modify).

**Relies on:** `LinkCreatedEvent` still starts the download before 201 (RQ-034); download, extraction rules, stored Content fields and Link JSON shape stay as they are (RQ-050, RQ-053, RQ-054, RQ-064, RQ-063); PATCH title/description stays (RQ-041).

**Out of scope:** synchronous extraction before 201; changing extraction itself; schema changes; regenerating metadata on refresh; search/QA behaviour; automatic UI refresh after add (the user reloads).

## Constraints and quality

No new dependency or service — the text is already extracted by RQ-054 and the fallback uses main text already held. Every changed production file arrives with tests: Javalin-level endpoint test, a focused write-back test, and React Testing Library with MSW for the form. Gates are the declared developer rules.

## Priority and lane

Priority medium. This looks like a small change — I'll take the light lane.

## Decisions

- The Add Link form takes only a URL; LinkLift extracts the title and short description from the content — asking for title and description rejected: those fields are left blank or filled with the URL in practice · stated
- Footprint as proposed: modify RQ-030/RQ-561/RQ-562, add RQ-502, rely on RQ-034/RQ-041/RQ-050/RQ-053/RQ-054/RQ-063/RQ-064, remove none — a wider footprint rejected: the listed behaviours stay as they are · accepted
- Description is the extracted meta description, else the first ~200 characters of extracted main text — RQ-055's 500-character summary and an empty description rejected: the fallback reuses already-extracted text and stays short · accepted
- No automatic UI refresh after add; the user reloads — a one-shot delayed refresh and polling rejected: `addLink` does not reload the list and `HomePage` fetches once on mount · accepted
- Light lane — full lane rejected: one behaviour, three modified and one added requirement · accepted
- Developer rules `java-developer` and `typescript-developer`, standards `CLAUDE.md` and `webapp/CLAUDE.md` — no rules or standards rejected: no readiness lens or shared conventions · accepted
- Model pin `opencode/hy4-flash-free` — no model rejected: candidates returned none and `open` requires a pin · accepted

## Open questions

None.

## Amendments
