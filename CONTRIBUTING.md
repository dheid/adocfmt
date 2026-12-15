# Contributing to adocfmt

Thank you for your interest in contributing to `adocfmt`! We welcome all contributions, from bug reports and
documentation improvements to new features and formatting rules. By participating, you agree to abide by our
[Code of Conduct](CODE_OF_CONDUCT.md).

This guide follows the path of a contribution. The rules themselves live in [AGENTS.md](AGENTS.md), which binds human
contributors and AI agents alike, and in the guides under [docs/](docs).

## 1. Start with an issue

- [Search the issues](https://github.com/dheid/adocfmt/issues?q=is%3Aissue) first.
- Report bugs with the [bug report form](https://github.com/dheid/adocfmt/issues/new?template=bug_report.yml) and
  include the AsciiDoc input and the expected and actual output. Suggest changes with the
  [feature request form](https://github.com/dheid/adocfmt/issues/new?template=feature_request.yml) and explain why.
  Ask questions in [Discussions](https://github.com/dheid/adocfmt/discussions).
- Say on the issue that you want to work on it before you start. For size L and up, and for any change to formatting
  output, agree on the approach there first. Small fixes need no issue.
- Write in English.

The maintainer triages every issue with labels and a milestone ([rules](AGENTS.md#7-issue-triage-labels--milestones));
you don't need to set them. Optional area labels and `bug prevention` group issues across milestones. A new issue is assigned to the maintainer automatically, which marks it for triage and
does not mean that someone works on it.

## 2. Set up your machine

- A JDK: Java 17 is the minimum, the current LTS (21) is recommended. The formatter check and
  [Error Prone](https://errorprone.info/) need JDK 21 or later to run; on JDK 17 to 20 the build skips them, and CI
  catches what they would find.
- Maven needs no installation: use the wrapper `./mvnw` (`mvnw.cmd` on Windows).
- In your IDE, enable annotation processing for [Lombok](https://projectlombok.org/).
- `shellcheck`, if you change a shell script.

## 3. Work on it

- [Commands](AGENTS.md#5-project-facts-commands--repository-specific-rules) for building and testing, and the
  [README](README.md#development) for running the CLI.
- [Test rules](AGENTS.md#5-project-facts-commands--repository-specific-rules): test-driven, with Before/After fixture
  pairs.
- [Code quality rules](docs/code-quality.md) for Java, tests included.
- Static analysis: every check runs in `./mvnw verify`, and a finding fails the build. `./mvnw verify -Dquick` skips
  Error Prone, NullAway, SpotBugs, PMD, CPD and japicmp for a quick local iteration; CI never uses it. A finding is
  fixed, not suppressed ([suppressions](docs/code-quality.md#8-suppressions-are-the-last-resort)).
- A new check is bound to `verify`, has its version in the parent POM (so Dependabot keeps it current), fails instead
  of only reporting, comes without a baseline of old findings, adds nothing to the runtime dependencies of `core`,
  uploads SARIF to code scanning if it can, is switched off by `-Dquick` and is described here.
- Nullness: every package is `@NullMarked` ([JSpecify](https://jspecify.dev/); a new package needs a
  `package-info.java`), so types are non-null unless annotated `@Nullable`.
  [NullAway](https://github.com/uber/NullAway) checks this as part of Error Prone on JDK 21 and later.
- [SpotBugs](https://spotbugs.github.io/) with [Find Security Bugs](https://find-sec-bugs.github.io/) checks the
  bytecode in `verify`; findings fail the build and show up in code scanning. A false positive goes into
  [`config/spotbugs/exclude.xml`](config/spotbugs/exclude.xml) with its reason.
- [PMD](https://pmd.github.io/) and its copy/paste detector CPD check the sources of both modules, tests included, in
  `verify`; findings fail the build and show up in code scanning. The rules, the project's own among them, and the
  reason for every exclusion are in [`config/pmd/ruleset.xml`](config/pmd/ruleset.xml).
- [japicmp](https://siom79.github.io/japicmp/) fails `verify` when the public API of `core` is no longer compatible
  with the latest release ([breaking changes](AGENTS.md#2-strict-constraints--guardrails)).
- [Architecture](docs/ARCHITECTURE.md): packages, the transformer pipeline and where new code goes. The
  `ArchitectureTest` classes of both modules enforce its boundaries with [ArchUnit](https://www.archunit.org/): `cli`
  uses only the public API of `core`, the packages are free of cycles, and `core` stays a library.
- [Command-line interface guidelines](docs/cli-guidelines.md) for the `adocfmt` command, its wrapper scripts, the
  GitHub Action and the release packages.
- Formatting: [Spotless](https://github.com/diffplug/spotless) formats Java, `pom.xml` and Markdown (except the
  generated `CHANGELOG.md`). Locally, `./mvnw verify` formats the files in place; commit the result. CI runs
  `./mvnw verify -Dspotless.goal=check` instead, which changes nothing and fails on an unformatted file. To fix such a
  failure, run `./mvnw verify` (or only `./mvnw -N spotless:apply`) and commit the changes. Formatting needs JDK 21
  or later; on JDK 17 to 20 the build skips it. Spotless keeps an index of the files it formatted in `.cache/spotless/`
  (ignored by Git, kept by `mvn clean`) and skips unchanged files; delete the folder to format every file again.
- Every run must keep the [invariants](README.md#features): idempotent, protected regions untouched, semantically
  equivalent, one trailing newline.
- A new or changed transformation is documented in [README *Code Style*](README.md#code-style).

## 4. Open a pull request

1. Fork the repository and create your branch from `main`.
2. Make sure `./mvnw -B verify` passes; keep the pull request small and focused.
3. Fill in the [pull request template](.github/PULL_REQUEST_TEMPLATE.md).
4. Use a [Conventional Commit](https://www.conventionalcommits.org/) title, such as
   `fix: keep tables with text before the first cell`. Pull requests are squash-merged, so the title becomes the commit
   message and the changelog entry; how types and breaking changes affect the version is described in
   [README *Versioning*](README.md#versioning). Do not edit `CHANGELOG.md` by hand.

A pull request that changes only Markdown, `docs/`, `_config.yml` (Pages), issue templates or `CODEOWNERS` skips the build and tests in CI;
CI then only checks the Markdown format (`./mvnw verify` formats it locally).

## 5. Review and merge

### Protection of `main`

A repository ruleset protects `main`:

- No force pushes, no deletion, linear history.
- Every change goes through a pull request, merged by squash or rebase, with all review threads
  resolved.
- The `Build (ubuntu-latest)`, `Build (windows-latest)`, `Analyze (java-kotlin)`, `Analyze (actions)`,
  `semantic-title` (PR title) and `dependency-review` checks are required, and CodeQL must report no new errors,
  warnings or high-severity security alerts.
- The `Build (macos-latest)` check is not required and does not run on pull requests: macOS runners are currently
  unavailable and the job hangs. It was removed from the ruleset and from the pull request matrix of `ci.yml`; to
  re-enable it, restore both.
- Agents enable auto-merge on every pull request they open ([AGENTS.md](AGENTS.md) §2).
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

## 6. Releases (maintainers)

[Release Please](README.md#versioning) publishes a release when its pull request is merged. Tags are reserved for the
maintainer.

## 7. Dependencies and security

- `core` has a single runtime dependency, `com.ibm.icu:icu4j`; a new one needs the maintainer's approval. The reasons
  behind each dependency are in [docs/LIBRARIES.md](docs/LIBRARIES.md).
- The build enforces the dependency rules, so `./mvnw -B verify` fails when one is broken: pinned plugin versions,
  neither dynamic nor duplicate versions, converging transitive dependencies, and every used dependency declared
  (`dependency:analyze-only`, with the exceptions explained in the parent `pom.xml`).
- Changes to workflows, Maven plugins or the release configuration follow [docs/SUPPLY_CHAIN.md](docs/SUPPLY_CHAIN.md).
- Report vulnerabilities privately, as described in [SECURITY.md](SECURITY.md).

Thank you for making `adocfmt` better!
