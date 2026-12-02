# Open scope notes

Written by the gate at golden. Nothing here blocked golden.

- O2.7 left out by the engineer (took the proposal): excluded: regenerate or overwrite title/description on content refresh (RQ-060) — a write-back placed in th... - Out of scope; refresh must not change stored metadata, so the write-back must be scoped to the initial add download.
- O2.8 left out by the engineer (took the proposal): excluded: change the RQ-054 extraction chain or use RQ-055's 500-character summary as the Link description ... - D3 rejected the 500-character summary and the empty description; extraction rules stay as built.
- O3.4 left out by the engineer (took the proposal): excluded: synchronous extraction before the 201 so the response itself carries the title/description — an a... - Explicitly out of scope; would delay the 201 past extraction and break RQ-030/RQ-034.
- O3.5 left out by the engineer (took the proposal): excluded: a one-shot delayed refresh or polling after add so the new metadata appears without a reload — a ... - D4 rejected both a delayed refresh and polling; adds traffic and UI state, the user reloads instead.
- D5.1 left out by the author: Process decision on review depth; no runtime behaviour to carry - lane choice is a review-process decision and opens no distinct runtime route.
- D6.1 left out by the author: Process decision selecting the readiness lens; conformance is checked by the rules' own gates - readiness-lens selection has no distinct runtime route; its gates are covered by 'C3'.
- D7.1 left out by the author: Authoring-environment pin; no runtime behaviour - model pin affects authoring only and opens no runtime route.
