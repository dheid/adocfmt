# Contributing to adocfmt

Thank you for your interest in contributing to `adocfmt`! We welcome all contributions, from bug reports and documentation improvements to new features and formatting rules.

## Code of Conduct

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).

## How Can I Contribute?

### Reporting Bugs

- Use the [Bug Report template](https://github.com/dheid/adocfmt/issues/new?template=bug_report.yml).
- Include as much detail as possible, especially the AsciiDoc input and the expected vs. actual output.

### Suggesting Enhancements

- Use the [Feature Request template](https://github.com/dheid/adocfmt/issues/new?template=feature_request.yml).
- Explain the "why" behind the suggestion and how it would improve the tool.

### Pull Requests

1. **Fork the repo** and create your branch from `main`.
2. **Add tests** for your changes. We maintain high standards for idempotence and semantic equivalence.
3. **Run the full suite**: `./mvnw verify` should pass.
4. **Follow the style**: Adhere to the existing coding style and project architecture (zero runtime dependencies for the core library).
5. **Small is better**: We prefer small, focused PRs.
6. **Use a Conventional Commit PR title**, such as `fix: keep tables with text before the first cell`. PRs are squash-merged, so the title becomes the commit message, and [Release Please](https://github.com/googleapis/release-please) builds the version and `CHANGELOG.md` from it. Do not edit `CHANGELOG.md` by hand.
7. **Mark breaking changes**: any change to formatting output is breaking (see *Versioning* in the README), even a bug fix. Use `!` after the type (`fix!: …`) or a `BREAKING CHANGE:` footer that says what changes for `--check` users.

A pull request that changes only Markdown, `docs/`, issue templates or `CODEOWNERS` skips the build and tests in CI; CI then only checks the Markdown format (`./mvnw verify` formats it locally).

### Protection of `main`

A repository ruleset protects `main`:

- No force pushes, no deletion, linear history.
- Every change goes through a pull request, merged by squash or rebase, with all review threads
  resolved.
- The `Build (ubuntu-latest)`, `Build (windows-latest)`, `Build (macos-latest)`,
  `Analyze (java-kotlin)`, `Analyze (actions)`, `conventional-commit` (PR title) and `dependency-review` checks are required,
  and CodeQL must report no new errors, warnings or high-severity security alerts.
- The repository admin can bypass the rules only when merging a pull request, never with a direct
  push. This is needed for Release Please pull requests: they are opened with the `GITHUB_TOKEN`,
  so the required checks do not run on them.

The project has a single maintainer, so the ruleset deliberately requires no approval and no code
owner review. Branches also need not be up to date with `main`, which would stall auto-merge. As a
consequence, the OpenSSF Scorecard *Branch-Protection* check stays well below 10. Revisit this when
there is a second maintainer.

### Dependabot pull requests

Dependabot pull requests are merged **automatically**, without a human review, as soon as all
required checks are green; a pull request with a failing check stays open. Changes to the
ruleset, the review rules or the workflows must keep it that way: no required approval or code owner
review that a Dependabot pull request cannot get, and no code owner in `.github/CODEOWNERS` for the
files Dependabot changes.

This includes major versions, so the required checks have to catch what an update can break:

- **Formatting output:** the fixture pairs and semantic-equivalence tests.
- **Command line interface:** `CliSnapshotTest` compares `--help`, `--version`, exit statuses and
  error messages with the files in `cli/src/test/resources/snapshots/`. After an intended change,
  rewrite them with `./mvnw verify -Dadocfmt.updateSnapshots=true` and review the diff.
- **Minimum Java version:** the Maven Enforcer rule `enforceBytecodeVersion` rejects runtime
  dependencies that need a newer Java than `maven.compiler.release`.
- **Licenses and vulnerabilities:** the dependency review workflow.

A Dependabot pull request whose checks fail stays open, and a maintainer fixes it on its branch. If
the fix changes the formatting output, give the pull request title `deps!:` and add a
`BREAKING CHANGE:` footer.

`dependabot-auto-merge.yml` enables auto-merge with the token of a GitHub App, because a merge
enabled with the `GITHUB_TOKEN` starts no workflow on `main`. The app is installed only on this
repository with write access to *Contents*, *Pull requests* and *Workflows*. Its client ID and
private key are stored as `AUTO_MERGE_APP_CLIENT_ID` and `AUTO_MERGE_APP_PRIVATE_KEY`, both as
Actions secrets and as Dependabot secrets.

### Issue Labels and Milestones

Maintainers triage every issue. A triaged issue has exactly one label from each of these
categories and a milestone:

- **Priority:** `priority: critical`, `priority: high`, `priority: medium`, `priority: low`
- **Size** (expected effort): `size: XXS`, `size: XS`, `size: S`, `size: M`, `size: L`,
  `size: XL`, `size: XXL`
- **Claude model** (recommended model for AI-assisted work): `claude-model: haiku`,
  `claude-model: sonnet`, `claude-model: opus`, `claude-model: fable`
- **Claude effort** (recommended reasoning effort): `claude-effort: low`, `claude-effort: medium`,
  `claude-effort: high`, `claude-effort: xhigh`, `claude-effort: max`

You don't need to set these when you open an issue; a maintainer adds them during triage. The
full rules for AI agents are in [AGENTS.md](AGENTS.md#7-issue-triage-labels--milestones).

## Development Environment

- **Java**: Current LTS (21) is recommended for development; the library targets Java 17 bytecode.
- **Maven**: Multi-module setup (`core`, `cli`).
- **Formatting**: [Spotless](https://github.com/diffplug/spotless) formats Java, `pom.xml` and Markdown (except the
  generated `CHANGELOG.md`). Locally, `./mvnw verify` formats the files in place; commit the result. CI runs
  `./mvnw verify -Dspotless.goal=check` instead, which changes nothing and fails on an unformatted file. To fix such a
  failure, run `./mvnw verify` (or only `./mvnw -N spotless:apply`) and commit the changes. Formatting needs JDK 21
  or later; on JDK 17 to 20 the build skips it.

## Dependency Rules

The build enforces these rules, so `./mvnw -B verify` fails when one is broken:

- `core` ships with `com.ibm.icu:icu4j` as its only runtime dependency. Any other dependency in
  `compile` or `runtime` scope is rejected; adding one needs the maintainer's approval
  ([AGENTS.md](AGENTS.md#2-strict-constraints--guardrails)).
- Every plugin has a pinned version, and dependency versions are neither dynamic nor declared
  twice.
- Transitive dependencies converge on one version, and all modules share the parent's version.
- Declare what you use and use what you declare (`dependency:analyze-only`). The exceptions are
  listed with their reason in the parent `pom.xml`.

## Code Quality

Java code in `core` and `cli`, tests included, follows [docs/code-quality.md](docs/code-quality.md): naming, modern
Java, Lombok, design, honest test APIs, the Clean Code yardstick, the Boy Scout Rule and when a check finding may be
suppressed (almost never). Its last sections list which tools will enforce which rule.

## Command-Line Interface Guidelines

The `adocfmt` command, its wrapper scripts, the GitHub Action and the release packages follow
[docs/cli-guidelines.md](docs/cli-guidelines.md). It turns POSIX, the GNU Coding Standards, clig.dev,
12 Factor CLI Apps, the Heroku CLI Style Guide, the Thoughtworks CLI guidelines, XDG, FHS and the
`NO_COLOR`/`FORCE_COLOR` conventions into numbered rules for this project. In short:

- stdout carries only the formatted document or the `--check` diff; every message goes to stderr.
- Exit status `0` = success, `1` = `--check` found files to change, `2` = any error.
- Errors read `adocfmt: FILE: message` and include the system's reason.
- New options get a long kebab-case name; a short alias only if it is a single character.
- No prompts, spinners, telemetry or network access; color only when the stream is a terminal and
  `NO_COLOR` is not set.

If your pull request touches the CLI, copy the review checklist from section 7 of that document into
the description.

## Correctness Invariants

Any formatting change must satisfy:
1.  **Idempotence**: `format(format(x)) == format(x)`.
2.  **Protected Regions**: Never modify content inside blocks like `----`, `....`, `++++`, `////`, or `[source]`, nor YAML front matter at the start of a document.
3.  **Semantic Equivalence**: The normalized HTML output must remain identical.

Thank you for making `adocfmt` better!
