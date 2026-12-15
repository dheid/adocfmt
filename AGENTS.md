# AGENTS.md

The rulebook of **adocfmt**, the AsciiDoc formatter, for AI coding agents and human contributors alike. Read it
completely before your first change in a session. Explicit instructions from the maintainer in the conversation
override it; absent such instructions, its rules are mandatory. [CONTRIBUTING.md](CONTRIBUTING.md) describes the
workflow around it and links here for the rules.

This is a **living document**: agents extend it on their own (section 8).

---

## 1. Mission & Core Directives (Spec-Driven Development)

Make adocfmt the formatter people trust with their documents: its output is **safe** (protected regions untouched),
**idempotent** and **semantically equivalent** to its input, its `--check` behaviour stays **stable** from release to
release, and it stays **fast** on large documents. Every change leaves the code measurably better than it was found:
clearer, better tested, safer or faster – never worse in any of these.

This repository follows **Spec-Driven Development (SDD)**. adocfmt formats other people's
source-controlled documents and gates CI pipelines (`--check` mode); an undocumented behavioral
change silently breaks every downstream `--check` build. Specs exist to prevent that.

- **Primary Rule:** WRITING CODE WITHOUT A SPECIFICATION IS FORBIDDEN. The agent writes the spec itself
  and **does not wait for approval**: the maintainer reviews it in the pull request (maintainer decision: a
  separate approval step before every change costs more than it protects). This applies to new
  transformations, CLI flags, config options, and any change to formatting output — not to pure refactors,
  typo fixes, or dependency bumps with no behavioral change.
- **Workflow Sequence:** Every non-trivial task follows:
  `Draft/Update Spec` -> `Write Tests (TDD)` -> `Implement` -> `Verify` -> `Pull request with the spec for review`
  (section 4).
- **No Speculation:** Do not guess at requirements that are ambiguous in a way that changes the output (e.g.,
  "should this rule apply inside tables?", "does this option interact with `oneSentencePerLine`?"). Ask a
  clarifying question in those cases; otherwise choose the conventional behaviour and state the assumption in the
  spec.

## 2. Strict Constraints & Guardrails

- **Git & Commits:** Agents MAY stage, commit, push and merge their own work, under these rules:
  - Commit only after the checks of section 5 ("Before a commit") passed, and only the files that belong to the
    task — no scratch files such as `spec_draft.md`, no build output, no secrets.
  - Work on a feature branch; never commit or push directly to `main`.
  - Write commit messages as [Conventional Commits](https://www.conventionalcommits.org/)
    (`feat:`, `fix:`, `docs:`, `chore:`, `build:`, …) like the existing history; mark breaking
    changes with `!` or a `BREAKING CHANGE:` footer.
  - Never rewrite published history: no `git push --force`, no rebasing or amending commits that
    were already pushed.
  - Agents MUST enable auto-merge (squash) on every pull request they open for their task, right after
    opening it (`gh pr merge --auto --squash`, or the `set_auto_merge` tool of the desktop app). GitHub then
    merges it without a human review once every required check is green and every review comment is
    addressed; the agent never merges by hand. The rules below still exclude some pull requests from auto-merge.
  - Never bypass the ruleset (`gh pr merge --admin`), even if the token in use allows it.
  - Never merge a Release Please pull request (it publishes a release) or a pull request that
    needs a manual step by the maintainer first, such as creating a secret.
  - `git tag` stays reserved for the human developer. Releases are published by
    `.github/workflows/release-please.yml` when a Release Please pull request is merged; a pushed
    tag starts no workflow.
- **Scope Limits:** Modify only files directly relevant to the current spec. Do not opportunistically
  refactor unrelated code, reformat unrelated files, or "clean up" code outside the task's scope. The one exception is
  the Boy Scout Rule of [docs/code-quality.md](docs/code-quality.md#7-boy-scout-rule): small, behaviour-preserving
  cleanups in files the task already changes, in their own commit; anything larger becomes an issue.
- **Breaking Changes:** Per `README.md` ("Versioning"), **any change to formatting output is a
  breaking change** for downstream `--check` consumers, even if it looks like a bug fix. Any
  change to public API (`core` package classes, `AsciidocFormatterConfig` fields, CLI flags,
  exit codes) requires explicit prior user approval and must be called out as breaking. `verify` compares the public
  API of `core` with the latest release on Maven Central (japicmp, `core/pom.xml`; offline: `-Djapicmp.skip`); list an
  approved incompatible change under its `<excludes>` and remove the entry after the release that contains it.
- **Releases & CHANGELOG:** `CHANGELOG.md` and all version numbers are maintained by Release
  Please from the Conventional Commits on `main`. Do not edit `CHANGELOG.md` or bump versions by
  hand. Instead, propose a Conventional Commit message / PR title (`feat:`, `fix:`, `perf:`,
  `deps:`, `chore:`, `test:`, `ci:`, …) and mark breaking changes (including any change to
  formatting output) with `!` or a `BREAKING CHANGE:` footer.
- **Zero Runtime Dependencies:** `core` intentionally ships with a minimal dependency footprint
  (`icu4j` for text/locale handling, consumed at runtime; `jspecify` nullness annotations and
  `lombok` are compile-time only). Do not add new runtime dependencies to `core` without
  explicit approval — this is a deliberate architectural constraint, not an oversight. Read
  [`docs/LIBRARIES.md`](docs/LIBRARIES.md) before proposing a library, and add a row there for every decision.
- **No New Root Files:** Do not create planning documents, scratch notes, or summary `.md` files
  in the repo root unless the user asks for them.
- **Language:** English everywhere – code, comments, commit messages, pull requests, issues and documentation – so
  that every contributor can read it, whatever language the conversation is in.

## 3. Specification Standards & Hierarchy

This repository has **no existing `/specs/` directory, ADRs, or OpenAPI/Protobuf definitions** —
it's a plain Java library/CLI, not a networked service. The Single Source of Truth for behavior
is, in order of authority:

1. **`README.md` → "Code Style" section** — the canonical description of every transformation,
   with Before/After AsciiDoc examples and its default on/off state. Any new or changed
   transformation MUST be documented here in the same format.
2. **`README.md` → "Invariants guaranteed by every run"** — the non-negotiable contract every transformation must satisfy:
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
   still deviates; fix those only through a spec, never as a drive-by change.

**For any new feature, draft a `spec_draft.md`** (scratch, not committed; its content goes into the pull request
description and into `README.md` and the fixtures) containing:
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

Do not pause after drafting: continue with the tests and the implementation. Stop and ask only for what section 2
reserves for explicit approval (public API, CLI flags, exit codes, new runtime dependencies) or when a requirement
is ambiguous as described under "No Speculation".

## 4. Agent Workflow

1. **Understand before changing:** search (`rg`, IDE) for usages, read the relevant code, fixtures and tests, check
   `git log` for context. Do not read the whole repository without need. Check the issue's labels and milestone
   (section 7).
2. **Check the spec:** look for the requested behavior in `README.md`'s Code Style section and the fixtures. If no
   spec covers it, draft `spec_draft.md` (section 3) and continue; the maintainer reviews the spec in the pull request.
3. **Analyse the impact** (read [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) before adding a package or a
   transformer, or when unsure where a class belongs; a transformation is a class of its own): transformations live in `core/src/main/java/org/drjekyll/adocfmt/internal/` (grouped into
   `block/`, `line/`, `setext/`, and top-level per-transformer classes), are wired together in `AsciidocFormatter`,
   configured via `AsciidocFormatterConfig`, and exposed as CLI flags in `cli/.../TransformationOptions.java` or `TableOptions.java`. Check
   whether a change to one transformer interacts with others (e.g., blank-line handling around tables and around
   headings). For any change to the CLI, the wrapper scripts, `action.yml` or `nfpm.yaml`, read
   `docs/cli-guidelines.md` first and identify the rules (`CLI-…` IDs) the change must satisfy.
4. **Plan small:** prefer a sequence of small, reviewable, green commits over one big change.
5. **Test first** (test rules in section 5): add fixture pairs under `core/src/test/resources/fixtures/<area>/<name>Before.adoc` /
   `<name>After.adoc`, and/or a focused unit test in the matching `core/src/test/java/.../internal/**/*Test.java`
   class, before writing implementation code.
6. **Implement minimally:** the smallest change that satisfies the spec's acceptance criteria, in the appropriate
   `internal` transformer class, following the patterns of section 5. No speculative generalization.
7. **Verify** with the targeted commands of section 5 while working, and with the checks of section 5 ("Before a
   commit") before committing.
8. **Review your own diff** as a strict reviewer: correctness, edge cases (empty input, protected regions, tables,
   nested lists, line endings), the invariants of section 3, scope (section 2), the code quality rules
   ([docs/code-quality.md](docs/code-quality.md)) and the Definition of Done (section 6).
9. **Commit** following section 2 ("Git & Commits"): one logical change per commit, a Conventional Commits subject in
   imperative mood, a body that explains why.
10. **Open the pull request** against `main`. The title follows Conventional Commits too, because the squash commit
    takes it; the allowed types are listed in `.github/workflows/pr-title.yml`. Fill in
    `.github/PULL_REQUEST_TEMPLATE.md` (`gh pr create --body` does not apply it by itself). Then enable auto-merge
    (§2 "Git & Commits").
11. **Before pushing more to an earlier pull request,** check that it was not merged already, because a merge deletes
    its branch and a push recreates it on `origin`: `test "$(gh api repos/dheid/adocfmt/pulls/<n> --jq .merged)" =
    false && git push`. If it was merged, start a new branch from `origin/main`. In Claude Code, `.claude/settings.json` enforces this with the
    hook `.claude/hooks/block-push-of-merged-branch.sh` (personal settings belong in `settings.local.json`).
12. **Report honestly** what was and was not verified, with the commands that ran.
13. **Update this file** if you learned something future agents need (section 8).

## 5. Project Facts, Commands & Repository-Specific Rules

**Project facts:**

- **Language / runtime:** Java, compiled with `maven.compiler.release` 17, so it runs on Java 17+; Java 21 is
  recommended for development.
- **Build:** multi-module Maven via the Maven Wrapper `./mvnw` (`adocfmt-parent` → `core`, `cli`).
- **Libraries:** Lombok (compile-time codegen), JSpecify (nullability annotations), ICU4J (locale-aware text
  processing in `core`), Picocli (CLI parsing in `cli`).
- **Tests:** JUnit 5 + AssertJ, AsciidoctorJ (test-only, for semantic HTML-equivalence assertions), coverage via
  JaCoCo.
- **Formatting:** Spotless: Google Java Format, `sortPom`, flexmark for `*.md`.
- **CI:** `.github/workflows/ci.yml` runs `./mvnw -B verify` for every pull request on Linux and Windows (macOS is
  switched off for pull requests, see [CONTRIBUTING.md](CONTRIBUTING.md#protection-of-main); Linux only on `main`) plus `shellcheck`; also CodeQL, dependency review, the PR title check, OpenSSF Scorecard and Release
  Please (`.github/workflows/`). On Linux, any warning of Maven, a plugin or the JVM in the build log (`[WARNING]`,
  `WARNING:`, `VM warning:`) fails the build, so fix every warning a local build prints.
- **Main class:** `org.drjekyll.adocfmt.cli.AsciidocFormatterCli`; the runnable jar is `cli/target/adocfmt.jar`.
- **License:** Apache License 2.0 (`LICENSE`).

**Commands** (from the repository root):

```bash
./mvnw -B verify                                         # everything CI runs: format, compile, tests, checks (~40 s)
./mvnw -B verify -Dquick                                 # without the static analysis, never for a commit
./mvnw -B test -pl core -am -Dtest=TitleCaseTransformerTest   # one test class (add #method for one test)
./mvnw -B test -pl core -am -Dtest='*Table*'             # all tests matching a pattern
./mvnw -B verify -pl cli -am                             # one module with all its checks
./mvnw -B -N spotless:apply -DspotlessFiles='.*\.md'     # format the Markdown files only
shellcheck pre-commit/adocfmt.sh cli/adocfmt-launcher.sh .claude/hooks/*.sh # check the shell scripts (CI does)
java -jar cli/target/adocfmt.jar --help                  # run the built CLI (after package)
```

- **Never leave out `-am` with `-pl`:** without it Maven takes the other modules (for `cli`: `core`) from
  `~/.m2/repository`, which may be outdated or come from another checkout. A `-Dtest` that matches tests in only some
  of the modules built is fine (the POM sets `surefire.failIfNoSpecifiedTests=false`); `-DargLine=...` adds options
  to the test JVMs without switching off coverage.
- **No `clean` before a build:** it only costs time, because the compiler recompiles changed sources and removes the
  classes of deleted ones. Add `clean` only after deleting or moving resources (fixtures included), because those stay
  in `target/` otherwise, after changing compiler options in a POM, because the compiler plugin does not recompile
  unchanged sources for them, or when a build behaves inexplicably.
- **Maven Daemon:** use `./mvnw`, not `mvnd` (maintainer decision for this project): the full build takes about
  30 s, so a warm JVM gains little, and one daemon serves every worktree, whose model cache can hand a worktree build
  the parent POM of another checkout.
- **Before a commit** that changes more than Markdown, `./mvnw -B verify` passes with zero test failures (and
  `shellcheck` if a script changed); the targeted commands above are for work in progress. A commit that changes only
  Markdown files (`*.md`, `docs/`) needs only the Markdown formatting command above, because CI checks nothing else
  for such pull requests.
- **Formatting** (Java via Google Java Format, `pom.xml` via sortPom, Markdown via flexmark) is auto-applied by the
  Spotless plugin during `process-sources` — running `./mvnw verify` both formats and builds. There is no separate
  "check" formatting step to invoke manually; just run the build, and commit its output, because CI passes
  `-Dspotless.goal=check` and fails on unformatted files. Formatting needs JDK 21+ (older JDKs skip it). If it touches files you did not intend to change, revert
  those hunks.
- Every glob that scans the repository (Spotless, and any future plugin or script) must exclude
  `.claude/worktrees/**`; agent worktrees live there and must not be reformatted by the main checkout.
- **Coverage:** JaCoCo measures every module; `./mvnw -B verify` fails below **80%** instructions, lines or branches
  per module (property `jacoco.minimum.coverage` in the parent POM), the same rule CI enforces overall and on changed
  files (`.github/workflows/ci.yml`). Lombok-generated code is not counted (`lombok.config`). New code must not drop
  coverage below this threshold.
- Coverage must never decrease ([#81](https://github.com/dheid/adocfmt/issues/81)). Do not build `main` again to
  compare: every push to `main` stores the `jacoco.csv` of each module as artifact `module-coverage` (30 days).
  After `./mvnw -B verify`, this prints the line coverage of `main` and then of your branch:

```bash
rm -rf target/main-coverage
gh run download -R dheid/adocfmt -n module-coverage -D target/main-coverage
awk -F, 'FNR>1 {m+=$8; c+=$9} END {printf "%.2f %%\n", 100*c/(m+c)}' target/main-coverage/*.csv
awk -F, 'FNR>1 {m+=$8; c+=$9} END {printf "%.2f %%\n", 100*c/(m+c)}' */target/site/jacoco/jacoco.csv
```

**Performance:** read [`docs/PERFORMANCE.md`](docs/PERFORMANCE.md) before changing a transformer's algorithm or a
regular expression, and before optimizing anything; it holds the budgets and how to measure them.

**Architectural patterns:**
- `VerbatimBlocks` takes the content of verbatim blocks out of the document before the first
transformation and puts it back after the last one, so a transformation never sees it; a new verbatim block kind
belongs there, not in the transformers. `FormattingOffRegions` does the same, after it, for `// adocfmt-off` regions.
- Each transformation is its own small, single-responsibility class under
`core/.../internal/` (e.g. `TrailingWhitespaceRemover`, `TitleCaseTransformer`,
`BlankLinesCollapser`), composed together in `AsciidocFormatter`. Follow this pattern for new
transformations rather than adding branches to an existing class.
- Configuration is immutable and built via the Lombok `@Builder` pattern on
`AsciidocFormatterConfig`; new options are added as new builder fields with an explicit
default, mirrored as a new CLI flag in `TransformationOptions` or `TableOptions`: a long kebab-case name, boolean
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

**Test rules** (production and test code of both modules):

- **Red – Green – Refactor is mandatory:** run the new test and see it fail for the expected reason (an assertion, not
  a compile error) before the change, and say in the pull request how it failed. Write no production code that no test
  demanded.
- **Legacy code:** pin the current behaviour with characterization tests (fixture pairs) before refactoring it.
- **Never** delete, weaken or `@Disabled` a test to get a build green: a failing old fixture means the output changed,
  which is breaking for `--check` users (section 2).
- **Golden masters:** fixture pairs pin the output; a deliberate change updates the `After.adoc` file and is marked
  breaking.
- **F.I.R.S.T.:** fast, independent, repeatable, self-validating, timely.
- **JUnit Jupiter and AssertJ only:** no Hamcrest, and no mocking framework without a reason (prefer small fakes).
- **One behaviour per test** with one `assertThat` chain, structured as Arrange/Act/Assert, without loops or `if`s
  around assertions; tests live in the package of the class under test and their names describe the behaviour. Split
  older tests with several assertions when you change them, not in a sweep of their own.
- **Deterministic:** no wall clock, no sleeps, no shared mutable state, no dependency on test order or on the default
  locale and charset; set `Locale` explicitly, because `TitleCaseTransformer` uses ICU and is locale-sensitive.
  The CLI reads configuration files: `cli/pom.xml` points `XDG_CONFIG_HOME` and `XDG_CONFIG_DIRS` of the tests at
  missing directories, but the search for `.adocfmt.properties` still walks up from `cli/`, so a test that depends on
  the options passes `--no-config` or its own `ConfigurationLocations`.
- **Coverage:** new and changed code has at least 90 % line coverage, and overall coverage never decreases (the
  commands above). Coverage is a floor, not a goal.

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
- No disabled, skipped or weakened tests, Spotless or CI checks to make a build pass.

**Code quality:** read [`docs/code-quality.md`](docs/code-quality.md) before writing or reviewing Java; its rules
apply to production and test code, and its section 9 lists the tools that enforce them. Error Prone runs inside
`javac` on JDK 21+ with opt-in checks as errors (listed with their reasons in the parent `pom.xml`); to fix many
findings at once, add `-XepPatchChecks:<Check> -XepPatchLocation:IN_PLACE` to its argument for one build, then
review the diff.

PMD and CPD run in `verify` with [`config/pmd/ruleset.xml`](config/pmd/ruleset.xml), so run them before the tests:
`./mvnw -B test-compile pmd:check pmd:cpd-check spotbugs:check`, then `verify` (in Claude Code, the hook
`.claude/hooks/require-static-analysis-before-verify.sh` insists on it, because a finding after the tests costs a
second run). The project rules at the end of the ruleset, and why they exist:

- `OneTypePerFile`: a type is found by its file name, and a class that needs a helper type has a second responsibility;
  only the Lombok builder of a public class is nested.
- `NoInterfaceSuffix`, `NoAbstractPrefix`: names say what a thing is, not how it is declared.
- `PrivateInstanceFields`: state is reached through behaviour.
- `AccessorNaming`, `UseLombokAccessor`, `UseLombokConstructor`, `UseLombokEquality`: accessors, constructors and
  equality are read at a glance and generated instead of maintained by hand.
- `UseAssertJ`: one assertion style, with readable failure messages.
- `UseExplicitTypes`: no `var`, lambda parameters included, so a diff is readable without an IDE.
- `NonPrivateMethodCanBeStatic`: a method that ignores its instance says so (Error Prone covers private methods).

Broken most easily:

- Full English names without noise words (`Manager`, `Helper`, `Util`, `Data`, `Info`); no magic numbers or strings.
- No `var`; `record`, `enum`, `switch` expressions and `sealed` types where they fit; `Optional` only as a return type,
  never `null` for an empty result.
- Lombok with the narrowest access level; no `@Data`, `@Value` or `@SneakyThrows`.
- Preconditions with `Objects.requireNonNull` and `IllegalArgumentException`/`IllegalStateException`, because `core`
  takes no new runtime dependency (no Guava).
- No `@VisibleForTesting` and no reflection in tests: split the class instead.
- A check finding is fixed, not suppressed; a suppression only for a provable false positive, as narrow as possible,
  with its reason next to it and listed in the pull request.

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
  drafted before implementation began and put into the pull request description for review, for any
  behavior-affecting change.
- [ ] Implementation covers 100% of the spec's acceptance criteria, expressed as passing
  Before/After fixtures and/or unit tests that were written first and seen failing (section 4).
- [ ] `./mvnw -B verify` passes locally with zero test failures, zero Spotless violations, and
  coverage at or above 80% overall and on changed files.
- [ ] Idempotence, protected-region safety, semantic HTML equivalence, and trailing-newline
  invariants are preserved (verified by tests, not assumed).
- [ ] `README.md` (Code Style / CLI options tables) is updated if the change is user-visible, and
  a Conventional Commit message (with `!` / `BREAKING CHANGE:` where needed) is proposed for
  the changelog. `CHANGELOG.md` is generated, not edited by hand.
- [ ] **Existing documentation is updated, not only new documentation added:** every statement the change makes
  wrong or incomplete is corrected in the same change (grep the Markdown files, `docs/` and `.github/` – whose
  templates and workflows repeat rules too – for the changed behavior, option, command or file name).
- [ ] Each fact lives in one place; other documents link to it instead of repeating it.
- [ ] Java changes follow `docs/code-quality.md`; every new suppression is justified there and listed in the pull
  request.
- [ ] CLI, script, Action and packaging changes satisfy `docs/cli-guidelines.md` (review checklist
  in its section 7), and its section 6 "Known deviations" is updated when a deviation is fixed or
  introduced.
- [ ] Changes to `.github/`, POM plugins, `nfpm.yaml` or the release configuration satisfy
  `docs/SUPPLY_CHAIN.md`.
- [ ] Every issue the agent created or worked on has one label from each label category and a
  milestone (see §7).
- [ ] Commits, pushes and merges by the agent follow §2 "Git & Commits": feature branch, after the
  checks of §5 "Before a commit", Conventional Commits, no force-push, no tags, auto-merge enabled on the pull request.
- [ ] The diff is minimal and focused: one logical change per commit, no dead code, no commented-out code.
- [ ] No temporary files, debug output, or scratch spec drafts remain in
  the codebase (scratch `spec_draft.md` files are working documents, not deliverables —
  remove them once the corresponding spec has been folded into `README.md`/fixtures).
- [ ] All text the change adds is in English (§2 "Language").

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

- **Optional labels:** add the fitting area (`area: core`, `area: cli`, `area: packaging`, `area: ci`, `area: docs`,
  `area: checks`). `area: checks` goes on every issue that introduces an automatic check, and `bug prevention` on every
  issue that prevents defects before users see them (tests, invariant checks, fuzzing, stricter compiler, build or
  review rules), so that this work can be planned across milestones.
- **Milestone:** assign the milestone the issue belongs to. If none fits, propose a new milestone
  to the user instead of leaving the issue without one.
- **Choosing values:** base size and model on the issue's acceptance criteria, not on its
  title. Any change to formatting output is breaking (§2), so give those issues at least
  `claude-model: opus` and `claude-effort: high`.
- **Splitting for smaller models** (maintainer decision, 2026-12-15: cheaper models wherever the risk allows):
  split an issue so that every decision that changes formatting output lands in one spec sub-issue, which keeps the
  floor above and ends with the spec as a comment on the parent issue, including complete Before/After fixture
  files. Implementation sub-issues that only apply such a settled spec may carry a smaller model and effort; they are
  blocked by the spec sub-issue and ask on the parent instead of deciding anything the spec leaves open. The parent
  becomes a tracking issue with `claude-model: haiku` and `claude-effort: low`.
- **Agents running on a cheaper model or lower effort** than an issue recommends should say so
  to the user before starting the work.
- Check with `gh issue list --search "no:milestone"` and by label category that no open issue
  breaks these rules.

## 8. Maintaining This File

Everyone who works on the project owns this file, agents included. **Agents update it on their own** when they:

- discover a non-obvious fact about the code, build or tooling that cost time to find;
- receive a correction or new requirement from the maintainer that applies beyond the current task (record it as a
  rule, with the reason);
- introduce a new convention, module, command or quality gate.

Rules for edits:

- Put the information where it belongs (the matching section); use section 9 only for learnings that do not fit
  elsewhere yet.
- Keep this file to what every session needs, because it is loaded into every agent session and its size costs time
  in each of them. Rules for one area and background belong in a topic guide under `docs/` (such as
  `docs/cli-guidelines.md` and `docs/SUPPLY_CHAIN.md`), with a short pointer here that says when to read it.
- Keep entries short, concrete and verifiable (name classes, commands, files). Each rule states its reason in one
  clause. State each rule once and refer to it by section number elsewhere.
- Remove or correct entries that have become wrong – stale guidance is worse than none.
- Never weaken a quality, security or compatibility rule without the maintainer's explicit consent; tightening is
  welcome.
- Keep section numbers stable, because `CONTRIBUTING.md`, `docs/`, `core/pom.xml` and `.github/workflows/ci.yml`
  refer to them.
- Include changes to this file in the same commit as the change that motivated them, or in a separate commit
  `docs: update AGENTS.md: <topic>`.

## 9. Learnings

Dated, short entries (`YYYY-MM-DD – finding – consequence`). Move them into the proper section once they turn into a
general rule; delete them once fixed.

- 2026-12-14 – `./mvnw -B verify` of the whole project takes about 40 s and a single test class with `-pl core -am`
  about 12 s – targeted commands save little time here, so run the full `verify` before every commit (section 5).

