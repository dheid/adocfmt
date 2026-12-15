# Supply chain and the OpenSSF Scorecard

The binding rules for every change to `.github/`, the Maven plugins and wrapper, `nfpm.yaml`, `action.yml` and the
release configuration. [AGENTS.md](../AGENTS.md) points here and lists the rules that are broken most easily.

**A change must never lower the score.** The rules below apply to every new or changed line, also where existing files do
not comply yet; the linked issues bring those files up to standard.

## Reading the current score

```bash
curl -sf https://api.securityscorecards.dev/projects/github.com/dheid/adocfmt \
  | jq -r '.score, (.checks[] | "\(.score)\t\(.name)\t\(.reason)")'
```

The [Scorecard workflow](../.github/workflows/scorecard.yml) publishes the result on every push to `main` and weekly;
its findings also appear under *Security → Code scanning*. Look at the result before and after touching CI, build, packaging
or release files.

## One rule per check

- **Token-Permissions** ([#56](https://github.com/dheid/adocfmt/issues/56)): every workflow starts with top-level
  `permissions: contents: read` (or `{}`). Grant write scopes per job, only those the job needs. No `write-all` or
  `read-all`, no write scope at top level.
- **Pinned-Dependencies** ([#57](https://github.com/dheid/adocfmt/issues/57)): pin every `uses:`, first- and
  third-party, to the full 40-character commit SHA with the version as trailing comment
  (`gh api repos/OWNER/REPO/commits/TAG --jq .sha`). Pin downloaded tools and verify their checksum; no `curl | sh`, no
  `[trusted=yes]` package sources.
- **Dangerous-Workflow**: no `pull_request_target` or `workflow_run` workflow that checks out or runs pull request code.
  Never put `${{ github.event.* }}` or `${{ github.head_ref }}` into `run:` – pass such values through `env:`.
- **SAST**: CodeQL (`Analyze (java-kotlin)`, `Analyze (actions)`) stays a required check on every pull request. Fix its alerts; dismiss one only
  with a written reason, and never weaken or delete the workflow to get green.
- **Vulnerabilities** ([#66](https://github.com/dheid/adocfmt/issues/66)): no dependency with a known vulnerability
  (`dependency-review` blocks it). Handle Dependabot security pull requests before anything else.
- **Binary-Artifacts**: never commit compiled or opaque binaries (`.jar`, `.class`, `.exe`, `.dll`, `.so`, archives,
  installers). The Maven wrapper stays script-only and keeps `distributionSha256Sum`. Images are fine.
- **Security-Policy** ([#59](https://github.com/dheid/adocfmt/issues/59)): keep [SECURITY.md](../SECURITY.md) accurate
  (contact, supported versions, automated checks).
- **License**: `LICENSE` stays untouched (Apache-2.0); new files and dependencies must be compatible with it.
- **Dependency-Update-Tool**: `.github/dependabot.yml` covers Maven, GitHub Actions and every composite action
  directory. Add new ones there in the same change.
- **CI-Tests**: every pull request is built and tested on Linux and Windows (macOS is switched off, see "Protection of `main`" in [CONTRIBUTING.md](../CONTRIBUTING.md)); never merge with a red check.
- **Branch-Protection** ([#58](https://github.com/dheid/adocfmt/issues/58)): everything reaches `main` through a pull
  request; never push to `main` or weaken the ruleset (see "Protection of `main`" in
  [CONTRIBUTING.md](../CONTRIBUTING.md)). If a required check is renamed, update the ruleset in the same change and tell
  the maintainer.
- **Code-Review** ([#65](https://github.com/dheid/adocfmt/issues/65)): agents never approve pull requests; they merge
  their own only by enabling auto-merge under the rules of [AGENTS.md](../AGENTS.md) §2. Merges without approval keep this check low, which is
  accepted. Keep `.github/CODEOWNERS` current. Dependabot pull requests are merged automatically and must stay that way
  (see "Dependabot pull requests" in [CONTRIBUTING.md](../CONTRIBUTING.md)).
- **Signed-Releases** ([#60](https://github.com/dheid/adocfmt/issues/60)): releases are built only by the release
  workflows. Never upload hand-built artifacts and never replace files of a published release. Every release asset is
  listed in `checksums.txt`, whose lines are the subjects of the SLSA provenance (`attestations.intoto.jsonl`, by the
  [SLSA attester](https://github.com/slsa-framework/actions); the older slsa-github-generator is archived) and of the
  GitHub artifact attestation; a new asset goes into `dist/` of the `assets` job, so it is covered automatically. How
  users verify a download is described in [README.md](../README.md#verifying-a-download).
- **SBOM** ([#61](https://github.com/dheid/adocfmt/issues/61)): a release asset or build change must not drop
  dependencies from the SBOM; generate it in the build, never by hand.
- **Packaging** ([#62](https://github.com/dheid/adocfmt/issues/62)): publishing stays in a GitHub Actions workflow that
  Scorecard recognizes (Maven Central deploy and GitHub release).
- **Fuzzing** ([#63](https://github.com/dheid/adocfmt/issues/63)): code that parses input stays reachable from a fuzz
  target; a new entry point for external data gets its own.
- **CII-Best-Practices** ([#64](https://github.com/dheid/adocfmt/issues/64)): keep README, CONTRIBUTING, SECURITY and
  the test and CI setup truthful; they back the answers of the OpenSSF Best Practices badge.
- **Maintained, Contributors** ([#67](https://github.com/dheid/adocfmt/issues/67)): triage issues, answer contributors
  and keep `good first issue` / `help wanted` labels meaningful.

## Workflow hygiene

- Review workflow diffs line by line. Never restructure or "clean up" workflows wholesale.
- Every new action or tool is justified in the pull request, pinned and minimally permitted in the same change.
- Every workflow has `concurrency` and every job has `timeout-minutes`, except a job that calls a reusable workflow,
  where GitHub does not allow it. Cancel superseded pull request runs, never
  running releases.
- No `paths` filter and no job-level `if` on a **required** check: a skipped job blocks merging forever (a skipped matrix
  job even reports an unexpanded name). Skip work with step conditions instead.
- Secrets live only in repository or environment secrets, are never echoed and never reach pull requests from forks.
- **The pull request pipeline must not get slower.** Report the run times of each affected workflow before and after in
  the pull request:

  ```bash
  gh run list --workflow <file> --json databaseId,createdAt,updatedAt
  ```
- Set up Java and the caches only through `.github/actions/setup-java-maven`; `cache-warm.yml` fills the Linux, Windows and
  macOS caches that pull requests read. Coverage and formatting run once, on Linux. The one exception is the `publish`
  job of `release-please.yml`: Scorecard's Packaging check (#62) matches `actions/setup-java` only among the steps of
  the job itself, so that job keeps a direct `actions/setup-java` step before the composite action.
- Dependency snapshots are submitted by `dependency-submission.yml`. Keep GitHub's "Automatic Dependency Submission"
  disabled; it cannot use these caches.

