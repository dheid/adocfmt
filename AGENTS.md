# AGENTS.md

Instructions for any AI coding agent working in this repository.
This file governs agent behavior. It does not override explicit, in-session instructions from
the human operator, but absent such instructions, these rules are mandatory.

---

## 1. Mission & Core Directives (Spec-Driven Development)

This repository follows **Spec-Driven Development (SDD)**. adocfmt formats other people's
source-controlled documents and gates CI pipelines (`--check` mode); an unreviewed behavioral
change silently breaks every downstream `--check` build. Specs exist to prevent that.

- **Primary Rule:** WRITING CODE WITHOUT AN APPROVED SPECIFICATION IS STRICTLY FORBIDDEN.
  This applies to new transformations, CLI flags, config options, and any change to formatting
  output — not to pure refactors, typo fixes, or dependency bumps with no behavioral change.
- **Workflow Sequence:** Every non-trivial task MUST follow:
  `Draft/Update Spec` -> `User Review & Approval` -> `Write Tests (TDD)` -> `Implement` -> `Verify`.
- **No Speculation:** Do not guess at ambiguous requirements (e.g., "should this rule apply
  inside tables?", "does this option interact with `oneSentencePerLine`?"). Ask a clarifying
  question instead of assuming.

## 2. Strict Constraints & Guardrails

- **Git & Commits:** Agents MAY stage, commit, push and merge their own work, under these rules:
  - Commit only after `./mvnw -B verify` passed, and only the files that belong to the task — no
    scratch files such as `spec_draft.md`, no build output, no secrets.
  - Work on a feature branch; never commit or push directly to `main`.
  - Write commit messages as [Conventional Commits](https://www.conventionalcommits.org/)
    (`feat:`, `fix:`, `docs:`, `chore:`, `build:`, …) like the existing history; mark breaking
    changes with `!` or a `BREAKING CHANGE:` footer.
  - Never rewrite published history: no `git push --force`, no rebasing or amending commits that
    were already pushed.
  - Agents MAY merge the pull request they opened for their task, without a human review: by
    squash, once every required check is green and every review comment is addressed.
  - Never bypass the ruleset (`gh pr merge --admin`), even if the token in use allows it.
  - Never merge a Release Please pull request (it publishes a release) or a pull request that
    needs a manual step by the maintainer first, such as creating a secret.
  - `git tag` stays reserved for the human developer. Releases are published by
    `.github/workflows/release-please.yml` when a Release Please pull request is merged; a pushed
    tag starts no workflow.
- **Scope Limits:** Modify only files directly relevant to the current spec. Do not opportunistically
  refactor unrelated code, reformat unrelated files, or "clean up" code outside the task's scope.
- **Breaking Changes:** Per `README.md` ("Versioning"), **any change to formatting output is a
  breaking change** for downstream `--check` consumers, even if it looks like a bug fix. Any
  change to public API (`core` package classes, `AsciidocFormatterConfig` fields, CLI flags,
  exit codes) requires explicit prior user approval and must be called out as breaking.
- **Releases & CHANGELOG:** `CHANGELOG.md` and all version numbers are maintained by Release
  Please from the Conventional Commits on `main`. Do not edit `CHANGELOG.md` or bump versions by
  hand. Instead, propose a Conventional Commit message / PR title (`feat:`, `fix:`, `perf:`,
  `deps:`, `chore:`, `test:`, `ci:`, …) and mark breaking changes (including any change to
  formatting output) with `!` or a `BREAKING CHANGE:` footer.
- **Zero Runtime Dependencies:** `core` intentionally ships with a minimal dependency footprint
  (`icu4j` for text/locale handling, `jspecify` for nullability annotations, both consumed at
  runtime; `lombok` is compile-time only). Do not add new runtime dependencies to `core` without
  explicit approval — this is a deliberate architectural constraint, not an oversight.
- **No New Root Files:** Do not create planning documents, scratch notes, or summary `.md` files
  in the repo root unless the user asks for them.

## 3. Specification Standards & Hierarchy

This repository has **no existing `/specs/` directory, ADRs, or OpenAPI/Protobuf definitions** —
it's a plain Java library/CLI, not a networked service. The Single Source of Truth for behavior
is, in order of authority:

1. **`README.md` → "Code Style" section** — the canonical description of every transformation,
   with Before/After AsciiDoc examples and its default on/off state. Any new or changed
   transformation MUST be documented here in the same format.
2. **`README.md` → "Invariants guaranteed by every run"** and **`CONTRIBUTING.md` → "Correctness
   Invariants"** — the non-negotiable contract every transformation must satisfy:
   - **Idempotent:** `format(format(x)) == format(x)`.
   - **Safe / Protected Regions:** content inside delimited blocks (`----`, `....`, `++++`,
     `////`), comments, directives, and YAML front matter is never modified.
   - **Semantic Equivalence:** input and output render to identical AsciidoctorJ HTML.
   - **Trailing Newline:** output always ends with exactly one newline.
3. **`AsciidocFormatterConfig` (core)** — the executable data contract for which transformations
   exist and their defaults. Treat its builder fields as the "schema."
4. **`core/src/test/resources/fixtures/**Before.adoc` / `**After.adoc` pairs** — the closest thing
   this project has to acceptance-test specs. Each transformation/option area has its own
   subdirectory (e.g. `fixtures/table/`, `fixtures/options/`).
5. **`docs/cli-guidelines.md`** — the binding contract for everything outside the Java API: CLI
   options and their naming, stdout/stderr usage, exit statuses, error message format, color,
   `--help`/`--version`, file writes, environment variables, configuration locations, wrapper
   scripts (`pre-commit/adocfmt.sh`, `cli/adocfmt-launcher.sh`, `action.yml`) and the package
   layout (`nfpm.yaml`). It integrates POSIX Utility Conventions, the GNU Coding Standards,
   clig.dev, 12 Factor CLI Apps, the Heroku CLI Style Guide, the Thoughtworks CLI guidelines, the
   XDG Base Directory Specification, FHS/Debian Policy and the ANSI/`NO_COLOR`/`FORCE_COLOR`
   conventions as numbered rules (`CLI-…`). Its section 6 lists where the current implementation
   still deviates; fix those only through an approved spec, never as a drive-by change.

**For any new feature, draft a `spec_draft.md`** (scratch, not committed) containing:
- **User Story:** who wants this and why.
- **Given/When/Then acceptance criteria**, expressed in terms of Before/After AsciiDoc snippets
(matching the README's existing style) — this project's natural "Given/When/Then" is literal
input/output text.
- **Data Contract:** exact new/changed field(s) on `AsciidocFormatterConfig` and/or new CLI
flag(s) (long kebab-case name, optional single-character short alias, default value), matching the
existing table conventions in `README.md` and the naming rules of `docs/cli-guidelines.md`
(`CLI-ARG`, `CLI-NAME`).
- **CLI impact (if the CLI, a script, the Action or the packages change):** the
`docs/cli-guidelines.md` rules that apply, cited by ID, and the filled-in review checklist from its
section 7.
- **Invariant impact:** explicitly confirm the change preserves idempotence, protected regions,
and semantic equivalence, or explain why an exception is justified.

Pause after drafting and wait for human review before writing any implementation code.

## 4. Execution Workflow for Agents

1. **Spec Verification:** Check `README.md`'s Code Style section and existing fixtures for
   coverage of the requested behavior. If no spec exists, draft `spec_draft.md` as described
   above and pause for human review — do not proceed to implementation.
2. **Impact Analysis:** Identify affected classes. Transformations live in
   `core/src/main/java/org/drjekyll/adocfmt/internal/` (grouped into `block/`, `line/`,
   `setext/`, and top-level per-transformer classes), are wired together in
   `AsciidocFormatter`, configured via `AsciidocFormatterConfig`, and exposed as CLI flags in
   `cli/.../AsciidocFormatterCli.java`. Check whether a change to one transformer interacts with
   others (e.g., blank-line handling around tables and around headings). For any change to the
   CLI, the wrapper scripts, `action.yml` or `nfpm.yaml`, read `docs/cli-guidelines.md` first and
   identify the rules (`CLI-…` IDs) the change must satisfy.
3. **Test-First Implementation:** Add fixture pairs under
   `core/src/test/resources/fixtures/<area>/<name>Before.adoc` /
   `<name>After.adoc`, and/or a focused unit test in the matching
   `core/src/test/java/.../internal/**/*Test.java` class, before writing implementation code.
   Confirm the new test fails first.
4. **Minimal Implementation:** Implement the smallest change that satisfies the spec's
   acceptance criteria in the appropriate `internal` transformer class. Follow existing patterns
   (small, single-responsibility transformer classes composed in `AsciidocFormatter`). No
   speculative generalization.
5. **Quality Verification:** Run `./mvnw -B verify` from the repo root (see §5) and confirm all
   tests pass, coverage thresholds hold, and Spotless formatting is clean before reporting the
   task done.

## 5. Repository-Specific Rules

**Stack:** Java 17+ (compiled at `--release 17`; README states runtime targets Java 17+, dev
guidance recommends Java 21), multi-module Maven (`adocfmt-parent` → `core`, `cli`), Lombok
(compile-time codegen), JSpecify (nullability annotations), ICU4J (locale-aware text
processing in `core`), Picocli (CLI parsing in `cli`), AsciidoctorJ (test-only, for semantic
HTML-equivalence assertions), JUnit 5 + AssertJ (testing).

**Commands:**
- Build everything and run the full test suite: `./mvnw clean install` (or `./mvnw -B verify`, as CI
does — this is the command that must pass before any task is considered done).
- Run a single module's tests: `./mvnw -pl core test` / `./mvnw -pl cli test`.
- Run the built CLI: `java -jar cli/target/adocfmt.jar --help`.
- Formatting (Java via Google Java Format, `pom.xml` via sortPom, Markdown via flexmark) is
auto-applied by the Spotless plugin during `process-sources` — running `./mvnw verify` both
formats and builds. There is no separate "check" formatting step to invoke manually; just run
the build.
- Every glob that scans the repository (Spotless, and any future plugin or script) must exclude
`.claude/worktrees/**`; agent worktrees live there and must not be reformatted by the main checkout.
- Coverage: JaCoCo instruments `core` during the build; CI enforces **80% minimum coverage**
overall and on changed files (`.github/workflows/ci.yml`). New code must not drop coverage
below this threshold.
- Coverage must never decrease ([#81](https://github.com/dheid/adocfmt/issues/81)). Do not build `main` again to
compare: every push to `main` stores the `jacoco.csv` of each module as artifact `module-coverage` (30 days).
After `./mvnw -B verify`, this prints the line coverage of `main` and then of your branch:

```bash
rm -rf target/main-coverage
gh run download -R dheid/adocfmt -n module-coverage -D target/main-coverage
awk -F, 'FNR>1 {m+=$8; c+=$9} END {printf "%.2f %%\n", 100*c/(m+c)}' target/main-coverage/*.csv
awk -F, 'FNR>1 {m+=$8; c+=$9} END {printf "%.2f %%\n", 100*c/(m+c)}' */target/site/jacoco/jacoco.csv
```

**Architectural patterns:**
- Each transformation is its own small, single-responsibility class under
`core/.../internal/` (e.g. `TrailingWhitespaceRemover`, `TitleCaseTransformer`,
`BlankLinesCollapser`), composed together in `AsciidocFormatter`. Follow this pattern for new
transformations rather than adding branches to an existing class.
- Configuration is immutable and built via the Lombok `@Builder` pattern on
`AsciidocFormatterConfig`; new options are added as new builder fields with an explicit
default, mirrored as a new CLI flag in `AsciidocFormatterCli`: a long kebab-case name, boolean
switches as picocli negatable options (`--x` / `--no-x`), and a short alias only if the option is
used often and the alias is exactly one character (`docs/cli-guidelines.md`, CLI-ARG-4/5/7).
Existing multi-character aliases such as `-nsh` stay for compatibility; do not add new ones.
- CLI behavior follows `docs/cli-guidelines.md`: stdout carries only the product (formatted text
or the `--check` diff), every message goes to stderr, exit statuses are 0 (ok), 1 (`--check`
found changes, nothing else) and 2 (any error), errors read `adocfmt: FILE: message`, and color
is decided per stream by `--color`, `NO_COLOR`, `FORCE_COLOR`, `TERM=dumb` and TTY detection.
- Tests favor **fixture-file pairs** (Before/After `.adoc` files) exercised through
`AsciidocFormatterTestSupport`, plus AsciidoctorJ-based semantic-equivalence checks, over
large inline string literals.

**Prohibited patterns:**
- No new runtime dependencies added to `core` without explicit user approval (zero-dependency
philosophy).
- No transformation that mutates content inside `----`, `....`, `++++`, `////`, or comment/
directive regions.
- No non-idempotent transformation (`format(format(x))` must equal `format(x)`).
- No breaking change to `AsciidocFormatterConfig`, CLI flags, or default formatting output
without explicit prior approval and a documented rationale (this is a SemVer-significant
change per `README.md`).
- No hardcoded secrets, credentials, or machine-specific paths.
- No unhandled checked exceptions swallowed silently — follow the existing pattern of narrow,
well-named exception types (e.g. `UnsupportedLineEndingException`).
- No CLI change that violates a MUST rule of `docs/cli-guidelines.md`; in particular no messages on
stdout, no new meaning for exit status 1, no ANSI escape sequences in files or in formatted
output, no prompts, spinners, pagers, telemetry or network access from the jar, no multi-character
short options, and no package files below `/usr/local` or `/opt`.

**Supply chain (`.github/`, Maven plugins and wrapper, `nfpm.yaml`, `action.yml`, release
configuration):** read [`docs/SUPPLY_CHAIN.md`](docs/SUPPLY_CHAIN.md) first; its rules are binding
and a change must never lower the OpenSSF Scorecard. Broken most easily:

- Pin every new or changed `uses:` to a full commit SHA with the version as comment.
- Top-level `permissions: contents: read`; write scopes only per job.
- No `${{ github.event.* }}` in `run:`; pass values through `env:`.
- No `paths` filter or job-level `if` on a required check; renaming one means updating the ruleset.
- The pull request pipeline must not get slower; report run times before and after.
- Dependabot pull requests stay merged automatically on green required checks, without a human
  review (see "Dependabot pull requests" in `CONTRIBUTING.md`).

## 6. Definition of Done (DoD)

A task is considered complete ONLY when:

- [ ] A specification (`spec_draft.md`, or an update to `README.md`'s Code Style section) was
  drafted and approved by the user before implementation began, for any behavior-affecting
  change.
- [ ] Implementation covers 100% of the spec's acceptance criteria, expressed as passing
  Before/After fixtures and/or unit tests.
- [ ] `./mvnw -B verify` passes locally with zero test failures, zero Spotless violations, and
  coverage at or above 80% overall and on changed files.
- [ ] Idempotence, protected-region safety, semantic HTML equivalence, and trailing-newline
  invariants are preserved (verified by tests, not assumed).
- [ ] `README.md` (Code Style / CLI options tables) is updated if the change is user-visible, and
  a Conventional Commit message (with `!` / `BREAKING CHANGE:` where needed) is proposed for
  the changelog. `CHANGELOG.md` is generated, not edited by hand.
- [ ] CLI, script, Action and packaging changes satisfy `docs/cli-guidelines.md` (review checklist
  in its section 7), and its section 6 "Known deviations" is updated when a deviation is fixed or
  introduced.
- [ ] Changes to `.github/`, POM plugins, `nfpm.yaml` or the release configuration satisfy
  `docs/SUPPLY_CHAIN.md`.
- [ ] Every issue the agent created or worked on has one label from each label category and a
  milestone (see §7).
- [ ] Commits, pushes and merges by the agent (if any) follow §2 "Git & Commits": feature branch, after a
  green `./mvnw -B verify`, Conventional Commits, no force-push, no tags.
- [ ] No temporary files, debug output, commented-out code, or scratch spec drafts remain in
  the codebase (scratch `spec_draft.md` files are working documents, not deliverables —
  remove them once the corresponding spec has been folded into `README.md`/fixtures).

## 7. Issue Triage: Labels & Milestones

Every issue MUST have **exactly one label from each of the four categories below and a
milestone**. This applies to every issue an agent creates, and to every issue it picks up to work
on: if labels or the milestone are missing, set them (or ask the user) before starting the work.
Labels outside these categories (`bug`, `enhancement`, `documentation`, `github_actions`, ...)
may be added on top.

|   Category    |                                                       Labels                                                       |                                                                                      Meaning                                                                                       |
|---------------|--------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Priority      | `priority: critical`, `priority: high`, `priority: medium`, `priority: low`                                        | How urgent the issue is.                                                                                                                                                           |
| Size          | `size: XXS`, `size: XS`, `size: S`, `size: M`, `size: L`, `size: XL`, `size: XXL`                                  | Expected effort, from minutes (XXS) to several weeks (XXL). Split XXL issues where possible.                                                                                       |
| Claude model  | `claude-model: haiku`, `claude-model: sonnet`, `claude-model: opus`, `claude-model: fable`                         | Recommended Claude model: Haiku for mechanical, well-specified work; Sonnet for routine engineering; Opus for design-heavy or tricky work; Fable for the hardest, open-ended work. |
| Claude effort | `claude-effort: low`, `claude-effort: medium`, `claude-effort: high`, `claude-effort: xhigh`, `claude-effort: max` | Recommended reasoning effort for that model.                                                                                                                                       |

- **Milestone:** assign the milestone the issue belongs to. If none fits, propose a new milestone
  to the user instead of leaving the issue without one.
- **Choosing values:** base size and model on the issue's acceptance criteria, not on its
  title. Any change to formatting output is breaking (§2), so give those issues at least
  `claude-model: opus` and `claude-effort: high`.
- **Agents running on a cheaper model or lower effort** than an issue recommends should say so
  to the user before starting the work.
- Check with `gh issue list --search "no:milestone"` and by label category that no open issue
  breaks these rules.

