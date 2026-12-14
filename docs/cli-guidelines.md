# Command-Line Interface Guidelines

This document is the binding design contract for everything a user of adocfmt touches outside the Java library API:
the `adocfmt` command, its options, its output, its exit status, the wrapper scripts (`pre-commit/adocfmt.sh`,
`cli/adocfmt-launcher.sh`), the GitHub Action, and the installation layout of the release packages.

It distils the established CLI standards listed in [Sources](#1-sources) into concrete, numbered rules for adocfmt.
Only what applies to adocfmt is included; what was deliberately left out is listed in
[Not applicable](#4-not-applicable-to-adocfmt), and where the sources disagree the decision is recorded in
[Conflicts between sources](#5-conflicts-between-sources-and-decisions).

The key words MUST, MUST NOT, SHOULD, SHOULD NOT and MAY are used as in RFC 2119.
Every rule has an ID (for example `CLI-OUT-2`) so reviews, issues and specs can cite it.

**Relation to the rest of the process.**
These guidelines do not replace the spec-driven workflow in [`AGENTS.md`](../AGENTS.md).
The CLI is a public interface: any change to options, output, exit status or environment variables still needs an
approved spec, must be listed in `CHANGELOG.md`, and is breaking when existing invocations or scripts would behave
differently (see [Compatibility](#315-compatibility-and-deprecation-cli-cmp)).
The current implementation does not yet meet every rule; known gaps are tracked in
[Known deviations](#6-known-deviations-of-the-current-implementation).
New code MUST follow these rules; existing deviations are fixed only through an approved spec, never as a drive-by change.

## 1. Sources

|                        Short tag                         |                                                                                                                           Source                                                                                                                            |                                        What adocfmt takes from it                                        |
|----------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------|
| **POSIX**                                                | [IEEE Std 1003.1-2024, Base Definitions, ch. 12 "Utility Conventions"](https://pubs.opengroup.org/onlinepubs/9799919799/basedefs/V1_chap12.html)                                                                                                            | Argument syntax, Utility Syntax Guidelines 1–14, `--`, `-` operand                                       |
| **GNU**                                                  | [GNU Coding Standards](https://www.gnu.org/prep/standards/standards.html) §4.2, §4.4, §4.5, §4.8 (incl. 4.8.1 `--version`, 4.8.2 `--help`), §4.10 option table, §6.9 man pages                                                                              | Long options, `--help`/`--version` content, error message format, robustness, option names               |
| **clig**                                                 | [Command Line Interface Guidelines](https://clig.dev/)                                                                                                                                                                                                      | Human-first output, streams, errors, color, signals, configuration precedence, env vars, future-proofing |
| **12F**                                                  | [12 Factor CLI Apps](https://jdxcode.medium.com/12-factor-cli-apps-dd3c227a0e46) (Jeff Dickey)                                                                                                                                                              | Help/version invocations, streams, error anatomy, fallback rules, startup time, XDG                      |
| **Heroku**                                               | [Heroku CLI Style Guide](https://devcenter.heroku.com/articles/cli-style-guide)                                                                                                                                                                             | Descriptions, flags vs. args, stdout/stderr split, color use, grep-parseable and stable output           |
| **TW**                                                   | [Thoughtworks: Elevate developer experiences with CLI design guidelines](https://www.thoughtworks.com/insights/blog/engineering-effectiveness/elevate-developer-experiences-cli-design-guidelines)                                                          | Consistent naming, expressive flags, no implicit steps, informative errors, machine-readable output      |
| **XDG**                                                  | [XDG Base Directory Specification 0.8](https://specifications.freedesktop.org/basedir/latest/)                                                                                                                                                              | Locations of cache and (future) configuration files                                                      |
| **FHS** / **Debian**                                     | [Filesystem Hierarchy Standard 3.0](https://refspecs.linuxfoundation.org/FHS_3.0/fhs/index.html), [Debian Policy](https://www.debian.org/doc/debian-policy/) ch. 9, 10, 12, [Debian Java Policy](https://www.debian.org/doc/packaging-manuals/java-policy/) | Installation layout of the `.deb`/`.rpm` packages, launcher scripts, man page, copyright file            |
| **ANSI** / **NO_COLOR** / **FORCE_COLOR** / **CLICOLOR** | [ansi.md (ANSI escape codes)](https://gist.github.com/fnky/458719343aabd01cfb17a3a4f7296797), [no-color.org](https://no-color.org/), [force-color.org](https://force-color.org/), [bixense.com/clicolors](https://bixense.com/clicolors/)                   | Which escape sequences may be used, and when color is on or off                                          |

## 2. Product context

The rules are written for what adocfmt is:

- a **single-command** formatter (no subcommands), comparable to `gofmt`, `rustfmt` or `prettier`;
- that reads AsciiDoc from **file operands, directory operands (walked recursively) or standard input**;
- that either prints the result, **rewrites files in place** (`-w`) or **checks** them (`-c`) and reports a diff;
- that runs unattended in **CI, pre-commit hooks and the GitHub Action** at least as often as interactively;
- that has **no network access, no prompts, no persistent state and no configuration file** (yet);
- that is shipped as a fat jar, a Windows launcher, `.deb`/`.rpm` packages, a Homebrew formula, a pre-commit hook and a
  composite GitHub Action.

## 3. Rules

### 3.1 Invocation and argument syntax (`CLI-ARG`)

- **CLI-ARG-1** Arguments MUST be parsed by picocli, never by hand. [clig, GNU §4.2]
- **CLI-ARG-2** Options and operands MUST be accepted in any order (`adocfmt -w a.adoc` ≡ `adocfmt a.adoc -w`), and
  the order of options MUST NOT change the result unless options are documented as mutually exclusive.
  [POSIX G9, G11, clig, TW]
- **CLI-ARG-3** The first `--` that is not an option-argument MUST end option parsing; every later argument is an
  operand even if it starts with `-` (`adocfmt -w -- -strange-name.adoc`). [POSIX G10, 12F]
- **CLI-ARG-4** A single-character short option MAY be grouped with others after one `-` (`-cw` would mean `-c -w`).
  Therefore new short options MUST be exactly one alphanumeric character; multi-character short options (such as the
  existing `-nsh`, `-tc`) MUST NOT be added, because they collide with grouping (`-tc` must read as `-t -c` under
  POSIX G14). [POSIX G3, G5, G14]
- **CLI-ARG-5** Every option MUST have a long name in kebab-case (`--table-max-line-width`). A short alias is optional
  and SHOULD be reserved for options that are typed frequently. [GNU §4.8, clig, TW]
- **CLI-ARG-6** An option-argument MUST be accepted both as a separate argument (`--table-layout EXPANDED`) and
  attached with `=` (`--table-layout=EXPANDED`, `-tl=EXPANDED`). [POSIX 12.1.2, G6]
- **CLI-ARG-7** Option-arguments SHOULD NOT be optional. Boolean switches SHOULD be modelled as picocli negatable
  options (`--title-case` / `--no-title-case`) rather than as options with an optional `=true|false` argument.
  [POSIX G7, clig]
- **CLI-ARG-8** An option that takes several values SHOULD take them as one comma-separated argument
  (`--exclude=build,target`) or by repeating the option. [POSIX G8, G11]
- **CLI-ARG-9** Option-arguments MUST be validated before any file is touched. A value of the right type but outside
  the allowed range MUST be reported as out of range, not as a syntax error, and MUST lead to exit status 2.
  [POSIX 12.1.6, clig "validate early"]
- **CLI-ARG-10** Options that contradict each other (for example `--check` and `--write`) MUST be declared mutually
  exclusive (picocli `@ArgGroup(exclusive = true)`) or their combined meaning MUST be documented in `--help` and the
  README. [POSIX 12.1.8, clig]
- **CLI-ARG-11** Picocli's unique-prefix abbreviation of options MUST stay disabled: users may only rely on names that
  are documented, so new options never break old abbreviations. [clig "future-proofing"]
- **CLI-ARG-12** On an unknown or mistyped option, the error MUST name the offending argument and SHOULD suggest the
  closest valid option (picocli does this already: `Possible solutions: --check`). The suggestion MUST NOT be applied
  automatically. [clig]
- **CLI-ARG-13** Secrets MUST NOT be accepted through options or environment variables (not that adocfmt has any).
  [clig]

### 3.2 Option naming (`CLI-NAME`)

- **CLI-NAME-1** The command name stays `adocfmt`: lowercase letters only, 2–9 characters. [POSIX G1, G2, clig]
- **CLI-NAME-2** When an option with an established meaning is added, it MUST use the established name and letter.
  Reserved for adocfmt:

  |      Name       | Short |                        Meaning                         |               Source                |
  |-----------------|-------|--------------------------------------------------------|-------------------------------------|
  | `--help`        | `-h`  | Show help and exit 0. Never used for anything else.    | GNU §4.8, POSIX, clig, 12F          |
  | `--version`     | `-V`  | Show version and exit 0                                | GNU §4.8, 12F                       |
  | `--check`       | `-c`  | Verify only, never write (adocfmt's dry run)           | existing, cf. `rustfmt`, `prettier` |
  | `--write`       | `-w`  | Rewrite files in place                                 | existing, cf. `prettier`, `gofmt`   |
  | `--quiet`       | `-q`  | Suppress non-essential output; `--silent` is a synonym | GNU §4.10, clig                     |
  | `--verbose`     | `-v`  | More information about progress                        | GNU §4.10                           |
  | `--debug`       | `-d`  | Diagnostic output and stack traces for bug reports     | GNU §4.10, clig                     |
  | `--color=WHEN`  |       | `auto`, `always`, `never`; `--no-color` = `never`      | clig, Heroku, 12F, CLICOLOR         |
  | `--exclude=PAT` |       | Skip paths matching a pattern during directory walks   | GNU §4.10 (`tar`)                   |
  | `--files-from`  | `-T`  | Read operands from a file (`-` = stdin)                | GNU §4.10 (`tar`)                   |
  | `--null`        | `-0`  | Operands from `--files-from` are NUL-separated         | GNU §4.10 (`xargs`)                 |
  | `--output`      | `-o`  | Output file, should a mode ever need one               | GNU §4.8, clig                      |
  | `--force`       | `-f`  | Override a safety refusal                              | GNU §4.10, clig, TW                 |

- **CLI-NAME-3** `-v` MUST NOT be used for `--version` (adocfmt reserves it for `--verbose`), and `-h` MUST NOT be used
  for anything but help. [clig, 12F]

- **CLI-NAME-4** Option names describe the effect, positively phrased (`--format-tables`, not `--dont-skip-tables`);
  the negative form is generated by picocli (`--no-format-tables`). [TW, Heroku]

- **CLI-NAME-5** Environment variables read by adocfmt or its scripts MUST be prefixed `ADOCFMT_`, consist of upper-case
  letters, digits and `_`, and hold single-line values. Well-known cross-tool variables (`NO_COLOR`, `FORCE_COLOR`,
  `TERM`, `TMPDIR`, `XDG_*`) are read under their standard names and MUST NOT be redefined. [clig]

### 3.3 Operands, files and standard streams (`CLI-IO`)

- **CLI-IO-1** Operands name **input** files or directories only. Output always goes to stdout or back into the same
  file (`-w`); an output path, if ever needed, is given by `-o`/`--output`. [GNU §4.8]
- **CLI-IO-2** The operand `-` MUST mean standard input (and the result goes to standard output). A file literally named
  `-` is reached as `./-`. [POSIX G13, clig]
- **CLI-IO-3** Without operands adocfmt reads standard input and writes standard output, like a Unix filter. When
  standard input is a terminal, adocfmt SHOULD print a one-line hint to stderr (for example
  `adocfmt: reading from standard input (press Ctrl-D to end, or see --help)`) instead of waiting silently; the
  behavior itself MUST NOT change. [clig, GNU §4.5]
- **CLI-IO-4** A directory operand is walked recursively; only regular files ending in `.adoc` or `.asciidoc`
  (case-insensitive) are selected, symbolic links are not followed, and files are processed in a stable, sorted
  order. An explicitly named file is always processed regardless of its extension. These rules MUST be documented in
  `--help` because they read files the user did not name. [clig "be explicit about actions outside the arguments", TW
  "avoid implicit steps"]
- **CLI-IO-5** Character encoding and line endings of every file MUST be preserved. Input that is not text (no charset
  can be detected) MUST be reported as an error, never formatted. [GNU §4.2, existing behavior]
- **CLI-IO-6** No arbitrary limits on file size, line length or number of files. Every character, including NUL and
  other non-printing characters, MUST survive a round trip unchanged unless a documented transformation changes it.
  [GNU §4.2]

### 3.4 Help and version (`CLI-HELP`)

- **CLI-HELP-1** `-h` and `--help` MUST print the help to **stdout** and exit **0**, regardless of other options and
  operands, and without doing any formatting. [GNU §4.8.2, POSIX, clig, 12F]
- **CLI-HELP-2** The help MUST contain, in this order: a one-line synopsis, a one-sentence description, the operands,
  the options (most frequently used first: `--check`, `--write`, then transformations, then the rest), the exit status
  table, a few **examples** of common invocations, and at the end the lines

  ```
  Report bugs to: https://github.com/dheid/adocfmt/issues
  adocfmt home page: <https://github.com/dheid/adocfmt>
  ```

  [GNU §4.8.2, clig, 12F, TW]

- **CLI-HELP-3** Every option and operand MUST have a description. Descriptions start with a capital letter, are
  written in the imperative or as a noun phrase, fit on one 80-column line where possible, and state the default
  (`Default: ${DEFAULT-VALUE}`). Within the help screen they follow one consistent punctuation style; the current
  style (full sentences ending in a period, as in picocli's built-in `-h`/`-V` texts) is kept. [Heroku, GNU §4.4]

- **CLI-HELP-4** A usage error (unknown option, invalid value, missing operand) MUST print the error and a **short**
  hint such as `Try 'adocfmt --help' for more information.` to **stderr** and exit **2**; it SHOULD NOT dump the whole
  help screen. [clig "concise help on misuse", GNU coreutils convention]

- **CLI-HELP-5** Help text MUST NOT contain ANSI escape sequences when stdout is not a terminal (see
  [Color](#38-color-and-terminal-output-cli-color)). [clig]

- **CLI-HELP-6** `-V` and `--version` MUST print to **stdout** and exit **0**, ignoring all other arguments. The output
  follows GNU §4.8.1:

  ```
  adocfmt 0.3.2
  Copyright (C) 2026 Daniel Heid
  License Apache-2.0: Apache License, Version 2.0 <https://www.apache.org/licenses/LICENSE-2.0>
  This is free software: you are free to change and redistribute it.
  There is NO WARRANTY, to the extent permitted by law.
  ```

  The first line is `adocfmt` followed by the version number after the last space, so scripts can parse it with
  `awk '{print $NF; exit}'`. The program name is a constant, never derived from the jar or script name. The copyright
  line names only the most recent year. The word `Copyright` is never translated. Additional lines MAY give the Java
  runtime version (`Java 21.0.5 (Eclipse Adoptium)`) because it matters for bug reports; library versions are only
  listed if they are needed for debugging. [GNU §4.8.1, 12F]

- **CLI-HELP-7** The version string MUST come from the build (Maven project version), not from a hard-coded literal,
  so the jar, the packages and `--version` can never disagree. [12F "What version am I on?"]

- **CLI-HELP-8** The README is the web documentation and MUST stay in sync with `--help`: every option, its default and
  the exit status table. [clig, 12F, Heroku]

- **CLI-HELP-9** A man page `adocfmt(1)` SHOULD be generated from the same picocli model (so it cannot drift from
  `--help`) and installed by the Linux packages (see [CLI-PKG-4](#313-installation-layout-cli-pkg)). [Debian Policy
  12.1, GNU §6.9, clig]

### 3.5 Output streams (`CLI-OUT`)

- **CLI-OUT-1** **stdout carries the product** of the command and nothing else: the formatted document (stdin mode or a
  single file without `-w`), and the diff in `--check` mode. A user MUST be able to redirect stdout to a file and get
  exactly that product. [clig, 12F, Heroku, TW]
- **CLI-OUT-2** **stderr carries messages**: errors, warnings, hints, progress and status lines such as
  `Formatted docs/a.adoc` or `Would format docs/a.adoc`. [clig, 12F, Heroku]
- **CLI-OUT-3** Success is quiet: by default one line per file that was changed (or would be changed), nothing per
  unchanged file, no banner, no summary unless `--verbose`. `-q`/`--quiet` suppresses everything except errors and the
  product on stdout. [clig, GNU §4.10]
- **CLI-OUT-4** Every state change MUST be reported: each file that `-w` rewrote is named once. [clig, TW "avoid
  implicit steps"]
- **CLI-OUT-5** Status lines are grep-friendly: one record per line, the path as given or as found by the directory
  walk (relative paths stay relative), no decoration, no table borders, no emoji. [Heroku, 12F, TW]
- **CLI-OUT-6** The `--check` diff format (`Diff in <file> at line <n>:`, `-`/`+`/space prefixes, three lines of
  context) and the status lines are output that CI logs and scripts depend on. Changing them is a user-visible change
  and goes into `CHANGELOG.md`; removing or renaming them is breaking. Exit status, not output text, is the supported
  machine interface. [Heroku "don't break scripts", clig]
- **CLI-OUT-7** No spinners, progress bars, cursor movement, screen clearing or alternate screens, ever. Output is
  line-oriented and appends only, so it is safe in CI logs and pipes. If progress output is ever added it goes to
  stderr and only when stderr is a terminal. [clig, 12F, Heroku, ANSI]
- **CLI-OUT-8** adocfmt MUST NOT start a pager. [clig — adocfmt runs mostly non-interactively]
- **CLI-OUT-9** Debug and diagnostic details (stack traces, detected charsets, timing) are shown only with `--debug`.
  stderr is not a log file: no timestamps and no level prefixes such as `[INFO]` without `--debug`. [clig, 12F]

### 3.6 Exit status (`CLI-EXIT`)

- **CLI-EXIT-1** The exit status is the machine interface and MUST be exactly:

  | Status |                                                                               Meaning                                                                                |
  |--------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
  | `0`    | Success. In `--check` mode: every file is already formatted. `--help` and `--version` also exit 0.                                                                   |
  | `1`    | `--check` only: at least one file would be changed. Never used for anything else.                                                                                    |
  | `2`    | Error: usage error, invalid option value, missing/unreadable/unwritable file, undetectable charset, I/O error, unsupported line ending, or any unexpected exception. |

  This matches `diff(1)`, `cmp(1)` and `prettier --check`, which also separate "differences found" (1) from "trouble"
  (2). [clig, POSIX, TW (adapted, see [Conflicts](#5-conflicts-between-sources-and-decisions))]

- **CLI-EXIT-2** Unexpected exceptions MUST map to 2, never to picocli's default 1, so a crash can never be mistaken
  for "unformatted files" in CI. [clig]

- **CLI-EXIT-3** The exit status MUST NOT be a count of errors or files (it wraps at 256). [GNU §4.2]

- **CLI-EXIT-4** When adocfmt is terminated by a signal it does not catch, the shell reports `128 + signal number`
  (130 for Ctrl-C); adocfmt MUST NOT turn an interrupt into 0 or 1. [clig]

- **CLI-EXIT-5** A run over several files SHOULD process all files and report every error before exiting with the
  highest-priority status (2 over 1 over 0), so one run shows all problems. Repeated errors of the same kind SHOULD be
  grouped rather than repeated verbatim. [clig "signal-to-noise"]

### 3.7 Error messages (`CLI-ERR`)

- **CLI-ERR-1** Errors go to stderr and use the GNU format for non-interactive programs, so editors and CI annotators
  can parse them:

  ```
  adocfmt: FILE: MESSAGE
  adocfmt: FILE:LINE: MESSAGE
  adocfmt: FILE:LINE:COLUMN: MESSAGE
  adocfmt: MESSAGE
  ```

  Line and column numbers start at 1. `MESSAGE` starts with a lower-case letter (it continues a sentence that began
  with the program name) and does not end with a period. [GNU §4.4]

- **CLI-ERR-2** An error caused by the operating system MUST include the file name, the program name and the system's
  reason: `adocfmt: docs/a.adoc: cannot write: Permission denied`, not `Not writable: docs/a.adoc` or
  `stat failed`. [GNU §4.2]

- **CLI-ERR-3** Expected errors MUST be phrased for humans and, where a fix is obvious, followed by one hint line
  (`adocfmt: hint: …` or `Try 'adocfmt --help' …`). No stack trace for expected errors. [clig, 12F, TW]

- **CLI-ERR-4** Unexpected errors print one line that names the problem and asks for a bug report with the issue URL;
  the stack trace is printed only with `--debug`. [clig, 12F]

- **CLI-ERR-5** Error codes, titles and documentation URLs per error (as suggested by 12F and TW) are not used: the
  exit status carries the category, and the message carries the cause. [decision, see
  [Conflicts](#5-conflicts-between-sources-and-decisions)]

- **CLI-ERR-6** Red MAY be used for the word `error` when stderr is a terminal, but meaning MUST never depend on color.
  [clig, ANSI]

### 3.8 Color and terminal output (`CLI-COLOR`)

- **CLI-COLOR-1** Color is decoration, never information: every colored element MUST also be distinguishable without
  color (the diff keeps its `-`, `+` and space prefixes and its `Diff in …` headers). [clig, no-color.org, ANSI]
- **CLI-COLOR-2** Whether a stream gets color is decided **per stream** (stdout and stderr separately), in this order;
  the first matching rule wins:
  1. `--color=always` → on; `--color=never` or `--no-color` → off. (Command line beats environment.)
  2. `NO_COLOR` set to a non-empty value (any value, also `0` or `false`) → off.
  3. `FORCE_COLOR` set to a non-empty value (any value, also `0`) → on. `CLICOLOR_FORCE` set to a non-empty value → on
     (legacy alias of `FORCE_COLOR`).
  4. `TERM=dumb` → off.
  5. The stream is not a terminal → off; otherwise on.

  An empty variable counts as unset. `NO_COLOR` intentionally wins over `FORCE_COLOR`, see
  [Conflicts](#5-conflicts-between-sources-and-decisions). [no-color.org, force-color.org, clicolors, clig, 12F,
  Heroku]

- **CLI-COLOR-3** Only these SGR sequences are used, in their 7-bit `ESC [` form: `0` (reset), `1` (bold), `31` (red),
  `32` (green), `33` (yellow), `36` (cyan) and `39` (default foreground). No 256-color or true-color codes (legacy
  Windows consoles degrade them), no OSC sequences, no palette changes, no 8-bit C1 introducers. [ANSI]

- **CLI-COLOR-4** Every colored segment MUST end with a reset (`ESC[0m`) on the same line, before the line break, and
  each escape sequence is written in one piece. [ANSI]

- **CLI-COLOR-5** Color assignment: red for removed lines and errors, green for added lines, yellow for warnings,
  cyan or bold for headers (`Diff in …`). Few colors in one place. [Heroku, clig]

- **CLI-COLOR-6** Escape sequences MUST NEVER be written into a file adocfmt creates or rewrites, and never into the
  formatted document on stdout. [12F, ANSI]

- **CLI-COLOR-7** In CI, color is enabled explicitly with `FORCE_COLOR=1` or `--color=always`; the GitHub Action MAY
  set `FORCE_COLOR=1` because GitHub renders ANSI colors although its stdout is not a terminal. [force-color.org]

### 3.9 Robustness, file writes and signals (`CLI-ROB`)

- **CLI-ROB-1** Check every file before changing any file: existence, readability, writability (with `-w`), charset
  and option values are validated up front. [clig "validate early", GNU §4.2]
- **CLI-ROB-2** In-place writes MUST be atomic: write the new content to a temporary file **in the same directory** as
  the target (so the rename stays on one file system), copy the original permissions, then `Files.move(…,
  ATOMIC_MOVE, REPLACE_EXISTING)`. An interrupted or failed run leaves every file either completely old or completely
  new. [clig "crash-only", GNU §4.2]
- **CLI-ROB-3** A symbolic link operand MUST stay a link: its target's content is replaced, not the link itself.
  Unchanged files MUST NOT be written at all (their modification time stays untouched). [clig "expect misuse"]
- **CLI-ROB-4** Temporary files are created with exclusive creation and owner-only permissions (`Files.createTempFile`)
  and are removed on every exit path. Temporary files that are not tied to a target directory go to `java.io.tmpdir`,
  which the launcher MAY set from `TMPDIR`. A run MUST cope with leftovers from a previous crashed run. [GNU §4.2,
  clig, FHS `/tmp`]
- **CLI-ROB-5** Ctrl-C (SIGINT) and SIGTERM MUST stop adocfmt promptly. Any cleanup in a shutdown hook is bounded in
  time and MUST NOT block termination. [clig "signals"]
- **CLI-ROB-6** Re-running adocfmt is always safe: formatting is idempotent (see `README.md`), so a run that was
  interrupted is completed by running it again. Concurrent runs on the same files MUST NOT corrupt them (atomic
  replace). [clig "recoverable", README invariants]
- **CLI-ROB-7** Behavior MUST NOT depend on the name the program was invoked under or on the jar's file name.
  Functional behavior MUST NOT depend on whether stdin, stdout or stderr are terminals; only cosmetics (color, the
  CLI-IO-3 hint) may. [GNU §4.5]
- **CLI-ROB-8** "Impossible" internal states throw an `IllegalStateException` (mapped to exit 2 and a bug-report hint
  by CLI-ERR-4) instead of being silently ignored. [GNU §4.2]

### 3.10 Performance (`CLI-PERF`)

- **CLI-PERF-1** `adocfmt --version` and formatting a small file SHOULD complete in under 500 ms on a developer
  machine (it currently takes about 0.1–0.3 s), and MUST stay under 2 s. Measure with `time`. Avoid expensive static
  initialization, class-path scanning, reflection-heavy frameworks and eager loading of unused transformers. [12F "be
  speedy", clig "responsive"]
- **CLI-PERF-2** Work that takes longer than about a second for large directory trees SHOULD report progress on
  stderr only with `--verbose` (see CLI-OUT-7). [clig, TW]

### 3.11 Environment variables (`CLI-ENV`)

- **CLI-ENV-1** Variables that adocfmt or its scripts read:

  |            Variable             |         Read by         |                               Meaning                               |
  |---------------------------------|-------------------------|---------------------------------------------------------------------|
  | `NO_COLOR`                      | `adocfmt`               | Disable color (CLI-COLOR-2)                                         |
  | `FORCE_COLOR`, `CLICOLOR_FORCE` | `adocfmt`               | Force color (CLI-COLOR-2)                                           |
  | `TERM`                          | `adocfmt`               | `dumb` disables color                                               |
  | `ADOCFMT_JAR`                   | `pre-commit/adocfmt.sh` | Use this local jar instead of downloading one                       |
  | `ADOCFMT_VERSION`               | `pre-commit/adocfmt.sh` | Release to download                                                 |
  | `XDG_CACHE_HOME`, `HOME`        | `pre-commit/adocfmt.sh` | Location of the downloaded jar (CLI-XDG-2)                          |
  | `JAVA_HOME`                     | launchers               | MAY be honored to pick the Java runtime; `java` on `PATH` otherwise |

  Every new variable MUST be added to this table and to the README. [clig]

- **CLI-ENV-2** adocfmt MUST work with no adocfmt-specific variable set; variables only change defaults. Command-line
  options always win over environment variables. [clig, Debian Policy 9.9]

- **CLI-ENV-3** adocfmt does not read `.env` files and does not read secrets from the environment. [clig]

### 3.12 Configuration and file locations (`CLI-XDG`)

adocfmt has no configuration file today. If one is introduced (through a spec), these rules apply:

- **CLI-XDG-1** Precedence, highest first: command-line options → environment variables → project configuration
  (a version-controlled file found in the working directory or its parents) → user configuration → system
  configuration → built-in defaults. [clig]
- **CLI-XDG-2** User files follow XDG: configuration in `$XDG_CONFIG_HOME/adocfmt/` (default `~/.config/adocfmt/`),
  cache in `$XDG_CACHE_HOME/adocfmt/` (default `~/.cache/adocfmt/`), state in `$XDG_STATE_HOME/adocfmt/` (default
  `~/.local/state/adocfmt/`). System-wide configuration is searched in `$XDG_CONFIG_DIRS` (default `/etc/xdg`), after
  the user directory. A variable that is unset, empty **or a relative path** MUST be treated as unset. [XDG]
- **CLI-XDG-3** The specification that introduces a configuration file MUST define whether files found at several
  levels are merged or whether only the most important one is used. [XDG]
- **CLI-XDG-4** Directories that adocfmt or its scripts create below an XDG base directory are created with mode
  `0700`; permissions of existing directories are never changed. Missing or unreadable configuration directories are
  skipped silently. [XDG]
- **CLI-XDG-5** On macOS, the cache MAY default to `~/Library/Caches/adocfmt` and on Windows to
  `%LOCALAPPDATA%\adocfmt` when the XDG variables are not set. [12F]
- **CLI-XDG-6** No program code assumes a fixed home directory path; it uses `HOME` / `user.home`. Configuration is
  never required: adocfmt must run sensibly without any dotfile. [FHS 3.8.1, Debian Policy 10.7.5]
- **CLI-XDG-7** adocfmt never modifies configuration files it does not own (`.pre-commit-config.yaml`, editor
  settings, …). [clig]

### 3.13 Installation layout (`CLI-PKG`)

The `.deb` and `.rpm` packages (built by `nfpm.yaml`) follow FHS 3.0 and the Debian (Java) Policy:

- **CLI-PKG-1** The launcher is installed as `/usr/bin/adocfmt` (mode `0755`, no `.sh` extension); the jar as
  `/usr/share/adocfmt/adocfmt.jar` (mode `0644`). A program-private jar belongs in `/usr/share/<package>`, not in
  `/usr/share/java` (which is for shared libraries) and not in `/usr/lib` (it is architecture-independent).
  [FHS, Debian Java Policy, Debian Policy 10.10]
- **CLI-PKG-2** Packages MUST NOT install anything below `/usr/local` (reserved for the local administrator) or `/opt`
  (reserved for add-on software outside the distribution's layout), and MUST NOT put executables in `/etc`.
  [FHS, Debian Policy 9.1.2]
- **CLI-PKG-3** The packages declare a dependency on a **headless** Java runtime of the minimum supported version
  (`default-jre-headless | java17-runtime-headless`, `java-17-openjdk-headless`). [Debian Java Policy]
- **CLI-PKG-4** The packages SHOULD install `/usr/share/doc/adocfmt/copyright` (the license notice and the upstream
  URL, uncompressed), `/usr/share/doc/adocfmt/changelog.gz` and the man page `/usr/share/man/man1/adocfmt.1.gz`
  (compressed with `gzip -9`). [Debian Policy 12.1, 12.5, 12.7]
- **CLI-PKG-5** A system-wide default configuration, if one ever exists, goes to `/etc/xdg/adocfmt/` and is marked as
  a configuration file. adocfmt keeps no data in `/var`. [FHS, XDG]
- **CLI-PKG-6** Homebrew installs the jar into the formula's `libexec` and generates the launcher with
  `write_jar_script`, which is Homebrew's equivalent of the layout above.
- **CLI-PKG-7** Installation instructions in the README are paired with uninstall instructions. [clig]

### 3.14 Launcher and wrapper scripts (`CLI-SH`)

Applies to `cli/adocfmt-launcher.sh`, `pre-commit/adocfmt.sh` and the shell steps of `action.yml`.

- **CLI-SH-1** Scripts start with `#!/bin/sh` and use POSIX `sh` only (no bashisms), use `set -e`, quote every
  expansion and end with `exec java … "$@"` so signals and the exit status pass through unchanged. [Debian Policy
  10.4, clig]
- **CLI-SH-2** Scripts write their own messages (download notices, errors) to **stderr**, prefixed with the program
  name (`adocfmt: downloading adocfmt 0.3.2 …`), so they never mix with adocfmt's stdout. A script's own errors exit
  with status 2, consistent with CLI-EXIT-1. [clig, GNU §4.4]
- **CLI-SH-3** Any network access is announced on stderr before it starts. Downloads go to a temporary file in the
  target directory and are moved into place only after they completed successfully, so an interrupted download never
  leaves a corrupt cached jar. Downloaded artifacts SHOULD be verified against the published checksums. [clig,
  GNU §4.2]
- **CLI-SH-4** The cache directory honors `XDG_CACHE_HOME` with the rules of CLI-XDG-2 and CLI-XDG-4.
- **CLI-SH-5** Scripts MUST NOT change behavior depending on their own name. [GNU §4.5]

### 3.15 Compatibility and deprecation (`CLI-CMP`)

- **CLI-CMP-1** Option names and short aliases, accepted values, defaults, exit statuses, environment variables, the
  `--check` diff format, the status lines and the GitHub Action / pre-commit inputs are **public interface**. [clig,
  Heroku]
- **CLI-CMP-2** Changes are additive: add a new option instead of changing the meaning of an existing one. [clig]
- **CLI-CMP-3** An option or alias that is replaced stays accepted for at least one minor release, prints a
  deprecation warning on stderr naming the replacement, is marked as deprecated in `--help` and in `CHANGELOG.md`, and
  is removed only in a major release (or, before 1.0, a minor release that is flagged as breaking). [clig]
- **CLI-CMP-4** Changing the default of an option, or the exit status for a situation, is breaking. [clig, README
  "Versioning"]

### 3.16 Privacy and dependencies (`CLI-PRIV`)

- **CLI-PRIV-1** adocfmt collects no telemetry and the jar never opens a network connection. The only network access
  in the whole distribution is the documented jar download of the pre-commit wrapper and the GitHub Action. [clig
  "analytics"]
- **CLI-PRIV-2** The CLI depends only on pure-Java libraries (no native code), keeps runtime dependencies few, and
  keeps build-time tools (for example picocli's code generator for man pages and completions) out of the runtime
  class path. [Heroku "dependencies", AGENTS.md]

## 4. Not applicable to adocfmt

These parts of the sources were considered and deliberately not adopted:

|                                  Topic                                  |           Sources            |                                                  Reason                                                   |
|-------------------------------------------------------------------------|------------------------------|-----------------------------------------------------------------------------------------------------------|
| Subcommands, topics, noun–verb structure, `help <command>`              | clig, 12F §11, Heroku, TW §1 | adocfmt is a single-command tool; adding subcommands would break every invocation                         |
| Interactive prompts, `--no-input`, confirmation dialogs, password input | clig, 12F §7, Heroku, TW §2  | adocfmt must run unattended; `--check` is the safe preview instead of a prompt                            |
| Tables, `--columns`, `--sort`, `--no-headers`, CSV output               | 12F §8, Heroku, TW §8        | No tabular output                                                                                         |
| `--json` / `--plain` output                                             | clig, Heroku, 12F §8         | Not needed today; exit status is the machine interface. To be specified if per-file reports are requested |
| Spinners, progress bars, OS notifications, emoji, ASCII art             | clig, 12F §6, TW §7–8        | Output is consumed by CI logs and pipes (CLI-OUT-7)                                                       |
| Pager                                                                   | clig                         | Mostly non-interactive use (CLI-OUT-8)                                                                    |
| Network timeouts, proxies (`HTTP_PROXY`, …), User-Agent                 | clig, 12F §3                 | The jar has no network access                                                                             |
| `EDITOR`, `SHELL`, `.env` files                                         | clig                         | No editing or shell sessions                                                                              |
| Plug-in license checks                                                  | GNU §4.9                     | No plug-in interface                                                                                      |
| Graphical interfaces                                                    | GNU §4.7                     | No GUI                                                                                                    |
| `XDG_DATA_HOME`, `XDG_RUNTIME_DIR`, `~/.local/bin`                      | XDG                          | No data files, sockets or user-local installs                                                             |
| `/var/lib`, `/var/cache`, `/opt`, `/usr/libexec`                        | FHS                          | No persistent state, no add-on layout, no internal helper binaries                                        |
| Cursor control, erase functions, screen modes, 256/true colors          | ANSI                         | Output is append-only and portable (CLI-COLOR-3, CLI-OUT-7)                                               |

## 5. Conflicts between sources and decisions

|               Question                |                                     Sources disagree                                      |                                                 Decision for adocfmt                                                 |
|---------------------------------------|-------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------|
| Exit status of `--check` with changes | TW: non-zero only on errors. clig/POSIX tools (`diff`, `cmp`): distinct codes per outcome | `1` = would change, `2` = error (CLI-EXIT-1). `--check` is a test, and a failed test must fail CI                    |
| No operands                           | 12F, clig: show help. Unix filter convention and GNU §4.5: behave the same on any device  | Read stdin (filter); only a hint on stderr when stdin is a terminal (CLI-IO-3)                                       |
| Behavior depending on TTY             | GNU §4.5: avoid. clig, 12F: adapt output to TTY                                           | Only cosmetics (color, hints) depend on the TTY (CLI-ROB-7)                                                          |
| Error format                          | GNU: `program: file:line: message`. 12F, TW: code, title, description, fix, URL           | GNU first line for parseability, plus an optional hint line; no error codes or per-error URLs (CLI-ERR-1, CLI-ERR-5) |
| Help description style                | Heroku: lower case, no period. GNU: capitalized usage messages                            | Capitalized, consistent within the screen; current period style kept to match picocli's built-in texts (CLI-HELP-3)  |
| `-v`                                  | 12F: version (unless verbose exists). clig: ambiguous, avoid for version                  | `-V` = version, `-v` reserved for verbose (CLI-NAME-3)                                                               |
| `NO_COLOR` vs. `FORCE_COLOR`          | force-color.org reference code: `FORCE_COLOR` wins. clicolors: `NO_COLOR` wins            | `NO_COLOR` wins (a user's accessibility preference beats a CI default); the command line beats both (CLI-COLOR-2)    |
| App-specific color variable           | clig, 12F: offer `MYAPP_NO_COLOR`. Heroku: `COLOR=false`                                  | Not added: `--color` plus the cross-tool variables cover all cases. `COLOR` is not read                              |
| Man page                              | Debian Policy: every program should have one. 12F: rarely worth it. GNU: optional         | Generate from the picocli model, so it costs nothing to maintain (CLI-HELP-9)                                        |
| Short options                         | POSIX: single characters only. Existing adocfmt: multi-character aliases (`-nsh`)         | Existing aliases kept for compatibility (CLI-CMP-1); new short options are single characters (CLI-ARG-4)             |
| Temporary files                       | GNU: use `TMPDIR`. Atomic replace needs the same file system as the target                | Sibling temporary file for in-place writes; `java.io.tmpdir` for everything else (CLI-ROB-2, CLI-ROB-4)              |

## 6. Known deviations of the current implementation

Measured against version 0.3.2 and the `main` branch at the time of writing. Each item needs an approved spec before
it is changed; items marked **breaking** change behavior that scripts can observe and need a `CHANGELOG.md` entry
flagged as breaking.

|         Rule          |                                                                   Current behavior                                                                    |                               Target                               |  Breaking?   |
|-----------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------|--------------|
| CLI-IO-2              | `adocfmt -` fails with `File not found: -`                                                                                                            | `-` reads stdin                                                    | no           |
| CLI-IO-3              | Without operands and with a terminal on stdin, adocfmt waits silently                                                                                 | One-line hint on stderr                                            | no           |
| CLI-OUT-2             | `Formatted <file>` and `Would format <file> (use -w to write)` go to stdout                                                                           | stderr                                                             | **breaking** |
| CLI-ERR-1/2           | Messages such as `File not found: x`, `Not writable: x`, `Error processing x: <exception message>` lack the `adocfmt:` prefix and the system's reason | `adocfmt: x: cannot open: No such file or directory`               | **breaking** |
| CLI-HELP-4            | A usage error prints the complete help screen to stderr                                                                                               | Error plus `Try 'adocfmt --help' for more information.`            | no           |
| CLI-HELP-2            | `--help` lacks examples, exit status table and the bug-report/home-page lines                                                                         | Add them                                                           | no           |
| CLI-HELP-6/7          | `--version` prints only `0.3.2`, hard-coded in `@Command(version = …)`                                                                                | GNU layout, version from the build                                 | **breaking** |
| CLI-HELP-9, CLI-PKG-4 | No man page, no `copyright` or changelog file in the `.deb`/`.rpm`                                                                                    | Generate and install them                                          | no           |
| CLI-ARG-4             | Multi-character short aliases (`-nsh`, `-tc`, `-tmlw`, …) conflict with POSIX grouping                                                                | Keep for compatibility; no new ones                                | (no change)  |
| CLI-ARG-7             | Booleans take an optional `=true|false` argument                                                                                                      | Add negatable `--no-…` forms, keep `=false` for compatibility      | no           |
| CLI-ARG-9             | `--table-max-line-width=-5` is accepted; too large values report `is not an int` instead of out of range                                              | Range check, exit 2                                                | **breaking** |
| CLI-ARG-10            | `-c -w` together rewrites files and exits 0 without a diff                                                                                            | Mutually exclusive, exit 2                                         | **breaking** |
| CLI-EXIT-2            | Unexpected runtime exceptions use picocli's default exit status 1, indistinguishable from "would change"                                              | Exit 2                                                             | **breaking** |
| CLI-EXIT-5            | The first failing file aborts the run                                                                                                                 | Process all files, report all errors                               | no           |
| CLI-IO-5              | A file whose bytes happen to be detected as some charset (for example binary data) is formatted                                                       | Reject non-text input                                              | **breaking** |
| CLI-COLOR-2           | Color uses picocli's `Ansi.AUTO` heuristic (honors `NO_COLOR`, `CLICOLOR`, `CLICOLOR_FORCE`, but not `FORCE_COLOR`; no `--color` option)              | Implement the precedence of CLI-COLOR-2 and `--color`/`--no-color` | no           |
| CLI-ROB-2             | `-w` writes with `Files.write` directly into the target                                                                                               | Atomic replace                                                     | no           |
| CLI-SH-2              | `pre-commit/adocfmt.sh` prints `Downloading adocfmt …` to stdout; errors lack the program prefix                                                      | stderr, `adocfmt:` prefix                                          | no           |
| CLI-SH-3              | The wrapper downloads directly to the cache path; an interrupted download leaves a corrupt jar that is reused                                         | Download to a temporary file, verify, then move                    | no           |
| CLI-SH-4              | The wrapper accepts a relative `XDG_CACHE_HOME` and creates the cache with default permissions                                                        | Ignore relative values, create with `0700`                         | no           |

## 7. Review checklist for CLI changes

Copy into the spec or pull request description of any change that touches the CLI, the scripts, the Action or the
packages:

- [ ] Options: long kebab-case name; short alias only if frequent and exactly one character; reserved names from
  CLI-NAME-2 respected; negatable instead of optional boolean argument.
- [ ] Every new option, value, default and environment variable is in `--help`, the README tables and
  `CHANGELOG.md`.
- [ ] stdout carries only the product; every message goes to stderr.
- [ ] Exit statuses 0/1/2 keep their meaning; unexpected errors map to 2.
- [ ] Error messages follow `adocfmt: FILE: message` and include the system's reason.
- [ ] No color without the CLI-COLOR-2 decision; no escape sequences in files or in the formatted document.
- [ ] Files are validated before any write; writes are atomic; unchanged files are not touched.
- [ ] No prompts, spinners, pagers, network access or telemetry.
- [ ] Startup time still under 500 ms (`time java -jar cli/target/adocfmt.jar --version`).
- [ ] Breaking? Then approved explicitly and flagged in `CHANGELOG.md` (CLI-CMP).
- [ ] Section 6 updated if the change fixes or introduces a deviation.

