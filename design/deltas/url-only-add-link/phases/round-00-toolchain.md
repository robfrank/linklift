# Round: Toolchain

<!-- A pinned delta's round document carries no Resolved Document Set and
     restates no test: it orders work and cites implementation.md rows by id. -->

## Gate Commands

| Gate | Command | Expectation |
| --- | --- | --- |
| dep-sync | `./mvnw -q dependency:resolve` | green |
| lint | `./mvnw -q rewrite:dryRun -DfailOnDryRunResults=true -Drewrite.failOnInvalidActiveRecipes=true` | override: owner |
| format-check | `npx --yes -p prettier@3.3.3 -p prettier-plugin-java@2.6.4 -p @prettier/plugin-xml@3.4.1 -c 'export NODE_PATH="$(dirname "$(dirname "$(command -v prettier)")")"; prettier --plugin="$(node -p "require.resolve(\"prettier-plugin-java\")")" --check src/main/java src/test/java'` | green |
| type-check | `./mvnw -q -DskipTests compile test-compile` | green |
| test-baseline | `timeout 300s ./mvnw -q test -Djacoco.skip=true` | green |
| test | `timeout 300s ./mvnw -q test jacoco:report` | green |

The `lint` gate is owner-run by the user-approved entry in `design/rule-overrides.yaml`; no other gate is overridden. Every other gate reads green on the checkout's skeleton before feature work begins.

### Round Scope

- Requirement IDs: no feature requirement is delivered here; the round only proves the selected toolchain is green.
- Deliverables: gate commands above, the repository configs and baseline dependencies as adopted.
- Depends on: none.

### Round Tests

- No Testing Plan row is delivered here; the feature tests are listed once in `implementation.md`.
