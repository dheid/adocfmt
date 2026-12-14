<!--
The title becomes the squash commit message: Conventional Commits with one of the types in
https://github.com/dheid/adocfmt/blob/main/.github/workflows/pr-title.yml, and `!` (or a `BREAKING CHANGE:` footer)
for any change to formatting output.
-->

## What and why

<!-- What changes, and why. -->

Closes #

## Checklist

- [ ] `./mvnw -B verify` passed locally, or the PR changes only Markdown ([commands](https://github.com/dheid/adocfmt/blob/main/AGENTS.md#5-project-facts-commands--repository-specific-rules))
- [ ] Test-driven: new behaviour has a fixture pair or unit test that failed without the change – say how ([test rules](https://github.com/dheid/adocfmt/blob/main/AGENTS.md#5-project-facts-commands--repository-specific-rules))
- [ ] Invariants hold: idempotence, protected regions, semantic equivalence, trailing newline ([invariants](https://github.com/dheid/adocfmt/blob/main/README.md#features))
- [ ] Formatting output unchanged – or marked breaking and README *Code Style* updated ([breaking changes](https://github.com/dheid/adocfmt/blob/main/AGENTS.md#2-strict-constraints--guardrails))
- [ ] No change to the CLI, scripts, Action or packages – or the [checklist from `docs/cli-guidelines.md`](https://github.com/dheid/adocfmt/blob/main/docs/cli-guidelines.md#7-review-checklist-for-cli-changes) is copied below
- [ ] No new runtime dependency in `core`, or approved in the issue ([dependencies](https://github.com/dheid/adocfmt/blob/main/docs/LIBRARIES.md))
- [ ] Documentation updated ([Definition of Done](https://github.com/dheid/adocfmt/blob/main/AGENTS.md#6-definition-of-done-dod))
- [ ] Boy Scout cleanups are in their own commit ([rule](https://github.com/dheid/adocfmt/blob/main/docs/code-quality.md#7-boy-scout-rule)); CI run time is not longer, or the reason is given

## Tested on

<!-- Commands, platforms – and what could not be tested. -->
