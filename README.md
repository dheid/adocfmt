# adocfmt

[![Java CI with Maven](https://github.com/dheid/adocfmt/actions/workflows/ci.yml/badge.svg)](https://github.com/dheid/adocfmt/actions/workflows/ci.yml)
[![Coverage](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fdheid%2Fadocfmt%2Fbadges%2Fcoverage.json)](https://github.com/dheid/adocfmt/actions/workflows/ci.yml)
[![OpenSSF Scorecard](https://api.securityscorecards.dev/projects/github.com/dheid/adocfmt/badge)](https://scorecard.dev/viewer/?uri=github.com/dheid/adocfmt)
[![Maven Central](https://img.shields.io/maven-central/v/org.drjekyll/adocfmt)](https://central.sonatype.com/artifact/org.drjekyll/adocfmt)
[![GitHub Release](https://img.shields.io/github/v/release/dheid/adocfmt)](https://github.com/dheid/adocfmt/releases/latest)
[![Java](https://img.shields.io/badge/Java-17%2B-blue)](https://adoptium.net/)

An opinionated AsciiDoc formatter for Java, the command line and [Spotless](#spotless-gradle-and-maven).

![adocfmt Banner](banner.png)

## Features

adocfmt applies a configurable set of transformations to AsciiDoc source files.
The following transformations are available (default state shown):

|          Transformation          | Default |                               Description                                |
|----------------------------------|---------|--------------------------------------------------------------------------|
| Normalize setext headings        | **on**  | Convert underline-style headings to ATX-style (`=` prefix)               |
| Collapse consecutive blank lines | **on**  | Reduce runs of blank lines to one, outside verbatim blocks and tables    |
| One sentence per line            | **on**  | Reflow paragraphs and list items so each sentence starts on its own line |
| Normalize block delimiters       | **on**  | Shorten delimiter lines to exactly four characters (e.g. `----`)         |
| Remove trailing header `=` signs | **on**  | Strip trailing `=` from headings (e.g. `== Title ==` → `== Title`)       |
| Remove trailing whitespace       | **on**  | Strip trailing whitespace from every line outside verbatim blocks        |
| Ensure heading blank lines       | **on**  | Surround each section heading with exactly one blank line                |
| Format tables                    | **on**  | Align table cells and format layouts                                     |
| Title case                       | off     | Apply title-case formatting to section headings and block titles         |
| Normalize list bullets           | off     | Normalise unordered list bullets to `* ` (or `- `)                       |
| Normalize ordered list markers   | off     | Replace explicit numbers (`1. `, `2. `) with the auto-number marker `. ` |
| Ensure source delimiters         | off     | Wrap bare `[source]`/`[listing]` blocks in `----` delimiters             |

**Invariants guaranteed by every run:**

- **Idempotent:** `format(format(x)) == format(x)`.
- **Safe:** The content of [verbatim blocks](#verbatim-blocks), comment blocks, directives, YAML front matter and
  [formatting off regions](#formatting-off-regions) is never modified.
- **Semantic:** Input and output render to identical normalised HTML (verified via AsciidoctorJ in tests).
- **Trailing Newline:** Formatted output always ends with exactly one newline, except that empty or whitespace-only input gives empty output ([FAQ](#why-is-the-output-empty-when-the-input-is-empty)).

Only space, tab, vertical tab, form feed, carriage return and line feed count as whitespace, as in Asciidoctor.
Every other character, such as the ideographic space (U+3000) or the line separator (U+2028), is content: it is never
removed, never ends a line and is never replaced by a line break.

## Code Style

This section describes the AsciiDoc style that adocfmt enforces.
The rationale behind each rule is consistent diffs, readable source, and
unambiguous structure -- not aesthetic preference.

### ATX Headings

Use `=`-prefixed headings (ATX style) instead of underline-style (setext) headings.
The level maps directly to the number of `=` signs: one for the document title, two
for the first section level, and so on.

```asciidoc
// Before
My Document Title
=================

Introduction
------------

// After
= My Document Title

== Introduction
```

Trailing `=` signs are also removed:

```asciidoc
// Before
== Installation ==

// After
== Installation
```

### Blank Lines Around Headings

Every section heading is surrounded by exactly one blank line on each side.
This makes section boundaries visible at a glance and avoids parser ambiguity.

```asciidoc
// Before
Some text.
== Next Section
More text.

// After
Some text.

== Next Section

More text.
```

### One Sentence Per Line

Each sentence in a paragraph or list item is placed on its own line.
This produces minimal, meaningful diffs: editing one sentence touches exactly one line,
and adding a sentence does not reflow the paragraph.

```asciidoc
// Before
AsciiDoc is a lightweight markup language. It is used for writing documentation. It can be converted to HTML, PDF, and other formats.

// After
AsciiDoc is a lightweight markup language.
It is used for writing documentation.
It can be converted to HTML, PDF, and other formats.
```

In a list item, the list marker stays in front of the first sentence.
A sentence that would start with a list marker (such as `2.`) stays on the line before,
because on its own line it would start a new list item.

```asciidoc
// Before
* AsciiDoc is a lightweight
markup language. It is used for writing documentation.

// After
* AsciiDoc is a lightweight markup language.
It is used for writing documentation.
```

Template tags of preprocessors such as Jekyll (Liquid) and Hugo are kept intact:
no line break is inserted inside `{% … %}` or `{{ … }}` (which includes `{%- -%}`, `{{< >}}` and `{{% %}}`),
and the text inside a tag is not changed.
A paragraph with a tag that spans several lines, or with an opening `{%` or `{{` that is not closed on the same line,
is left unchanged.
An attribute reference such as `{name}` is not a tag.

```asciidoc
// Before
See {% include note.html content="A. Bc. Def." %} for details. Next sentence.

// After
See {% include note.html content="A. Bc. Def." %} for details.
Next sentence.
```

Common abbreviations (e.g. `Dr.`, `etc.`, `ca.`) are recognised and do not trigger a split.

Unicode spaces after a sentence, such as the non-breaking space (U+00A0) or the ideographic space (U+3000), stay at the
end of its line, and the sentence ends there if a space or a line break follows them.
A Unicode space directly before the next word keeps both sentences on one line.

```asciidoc
// Before (· stands for U+00A0)
Ends with it.·
Next line. Then.·Between sentences.

// After
Ends with it.·
Next line.
Then.·Between sentences.
```

### Consecutive Blank Lines

At most one consecutive blank line is permitted.
Multiple blank lines carry no structural meaning in AsciiDoc and are collapsed to one.
Verbatim blocks and tables keep theirs, because blank lines are significant there (e.g. in literal table cells).

```asciidoc
// Before
First paragraph.



Second paragraph.

// After
First paragraph.

Second paragraph.
```

### Verbatim Blocks

The content of listing (`----`), literal (`....`), passthrough (`++++`), comment (`////`) and backtick fenced blocks
comes out byte for byte: no transformation applies to it, not even trailing whitespace removal. The same holds for
`--` and `____` blocks styled `source`, `listing`, `literal`, `verse`, `pass`, `stem` or `comment`, and for verbatim
blocks nested in other blocks or in table cells. An unclosed block reaches to the end of the enclosing block or of the
document. The content of other blocks, such as example or sidebar blocks, is formatted like normal text.

### Formatting Off Regions

A region between the line comments `// adocfmt-off` and `// adocfmt-on` comes out byte for byte, both comment lines
included. Use it for hand-wrapped prose, ASCII art in a paragraph or syntax of a preprocessor adocfmt does not know.

- A marker is a whole line: `//`, optional spaces or tabs, `adocfmt-off` or `adocfmt-on`, optional trailing spaces or
  tabs (so `//adocfmt-off` works too). Any other line, such as `// adocfmt: off` or an indented one, is an ordinary
  comment.
- Without an `adocfmt-on`, the region reaches to the end of the document.
- Markers inside [verbatim blocks](#verbatim-blocks) and front matter are content, not markers. An `adocfmt-off` inside
  a region and an `adocfmt-on` outside of one are ordinary comments.
- The lines around a region are formatted as usual, with the region treated like a single comment line: blank lines
  before and after it are still collapsed, and headings still get their blank lines. As after any comment line, text
  that directly follows a region continues the paragraph or list item the region ends in; leave a blank line after
  `// adocfmt-on` to start a new block.

```asciidoc
// Before
First.   Second.



// adocfmt-off
Keep.   This.   As.   Is.
// adocfmt-on

Third.   Fourth.

// After
First.
Second.

// adocfmt-off
Keep.   This.   As.   Is.
// adocfmt-on

Third.
Fourth.
```

### Block Delimiters

Block delimiter lines use exactly four characters, regardless of how many were written originally.
This removes visual noise and prevents mismatched delimiter lengths from silently breaking block structure.

```asciidoc
// Before
--------
$ echo hello
--------

// After
----
$ echo hello
----
```

### Front Matter

A YAML front matter block, as used by Jekyll (jekyll-asciidoc), Antora extensions and any
tool that sets `skip-front-matter`, is kept as it is.
It starts with a first line that is exactly `---` and ends with the next line that is exactly `---`;
without that closing line there is no front matter.
The lines after the block are formatted as a document of their own: no blank line is inserted
between the closing `---` and the document title.

```asciidoc
// Before
---
title: Foo. Bar baz.
layout: post
---
= Doc

First sentence. Second sentence.

// After
---
title: Foo. Bar baz.
layout: post
---
= Doc

First sentence.
Second sentence.
```

### Source Blocks (optional, off by default)

`[source]` and `[listing]` attribute lines that are not followed by `----` delimiters
have them added automatically, ensuring the code is rendered as a verbatim block.
Block titles and line comments between the attribute line and the code belong to the block, not to the code,
so the opening delimiter goes after them; a block that already has a delimiter after them is left as it is.

```asciidoc
// Before
[source,java]
int x = 1;

[source,java]
.Example
int y = 2;

// After
[source,java]
----
int x = 1;
----

[source,java]
.Example
----
int y = 2;
----
```

### List Bullets (optional, off by default)

By default, unordered list items use `*` as the bullet character.
The `-` form is converted for consistency.

```asciidoc
// Before
- Item A
- Item B

// After
* Item A
* Item B
```

With `--list-bullet=HYPHEN` (`listBullet(ListBullet.HYPHEN)`), `*` items become `-` items instead.
`-` has only one level in AsciiDoc, so nested items keep their `**`, `***`, … markers.

```asciidoc
// Before
* Item A
** Nested
* Item B

// After
- Item A
** Nested
- Item B
```

A list that already uses the target bullet keeps all its bullets, because there the other bullet starts a nested
level.
This holds for the whole list as Asciidoctor reads it, including its nested ordered and description lists, its indented
items and its items after blank lines.
A list ends only at a line that is not a list item and follows a blank line (paragraph text, a section title, a block
attribute or title line, a `//` comment), or at a delimited block that is not attached with `+`.

```asciidoc
// Before: c is nested below b, and b below a
* a
** b
- c

// After: unchanged, since the list already uses *
* a
** b
- c
```

So does a list with a line such as `- - -` or `* * *`, which Asciidoctor may render as a thematic break.
A `-` or `*` line that only continues a paragraph is not a list item and stays unchanged.

### Ordered Lists (optional, off by default)

Ordered list items use the AsciiDoc auto-numbering marker `.` instead of explicit numbers.
This prevents numbering from going out of sync when items are reordered.
A numbered line that only continues a paragraph, such as a wrapped sentence starting with `2024.`, is not a list item
and stays unchanged; the same applies to a `-` line in a paragraph.

```asciidoc
// Before
1. First
2. Second
3. Third

// After
. First
. Second
. Third
```

### Title Case (optional, off by default)

Section headings and block titles are formatted in title case.
Short words (articles, conjunctions, short prepositions) are lowercased unless they
appear as the first or last word.

```asciidoc
// Before
== getting started with the cli

// After
== Getting Started with the CLI
```

## Installation

Requires **Java 17+**.

### Debian / Ubuntu

Download the `.deb` from the latest release and run:

```bash
sudo apt install ./adocfmt_<version>_all.deb
```

### Fedora / RHEL / CentOS

Download the `.rpm` from the latest release and run:

```bash
sudo dnf install ./adocfmt-<version>.noarch.rpm
```

### macOS (Homebrew)

```bash
brew install drjekyll-org/tap/adocfmt
```

The `.deb`, `.rpm` and Homebrew packages install a man page: `man adocfmt`. It is generated from the same model as
`--help`.

### Windows

Download `adocfmt.exe` from the latest release. Ensure Java 17+ is on your PATH.

### Universal (Any Platform)

Download `adocfmt.jar` from the latest release and run:

```bash
java -jar adocfmt.jar [args]
```

### Verifying a Download

Every release after 0.3.2 carries `checksums.txt`, [SLSA Build Level 3](https://slsa.dev) provenance (`attestations.intoto.jsonl`) and a GitHub artifact attestation for all of its files.
Releases also carry a [CycloneDX](https://cyclonedx.org) SBOM (`adocfmt-<version>.cdx.json`) that lists the dependencies of the jar.
Download the file you need and `attestations.intoto.jsonl` from the same release, then check with [`slsa-verifier`](https://github.com/slsa-framework/verifier) that the file was built from `main` of this repository by its release workflow:

```bash
slsa-verifier build attestations.intoto.jsonl adocfmt.jar \
  --param expected_source:github.com/dheid/adocfmt \
  --param expected_branch:main \
  --param 'trusted_builders:[https://github.com/dheid/adocfmt/.github/workflows/release-please.yml]' \
  --require-signatures --level 3
```

`slsa-verifier` accepts several files after the attestation.
With the GitHub CLI, `gh attestation verify adocfmt.jar --repo dheid/adocfmt` checks the attestation instead, and `sha256sum --ignore-missing -c checksums.txt` checks only the checksums.

### Uninstalling

Remove the package with the tool that installed it:

```bash
# Debian / Ubuntu (add "purge" to also remove configuration files)
sudo apt remove adocfmt
```

```bash
# Fedora / RHEL / CentOS
sudo dnf remove adocfmt
```

```bash
# macOS (Homebrew)
brew uninstall adocfmt
```

Optionally remove the tap as well with `brew untap drjekyll-org/tap`.

For the universal jar or the Windows executable, delete the file you downloaded (`adocfmt.jar` or `adocfmt.exe`).

For the pre-commit hook, remove the `adocfmt` entries from `.pre-commit-config.yaml` and run `pre-commit clean` to drop the hook repository that pre-commit cached.
The hook also caches the jar it downloads in `$XDG_CACHE_HOME/adocfmt/` (default `~/.cache/adocfmt/`); delete that directory to remove it:

```bash
rm -rf "${XDG_CACHE_HOME:-$HOME/.cache}/adocfmt"
```

## Usage

### Java Library

Requires Java 17+. Add the core module to your project:

<!-- x-release-please-start-version -->

```xml

<dependency>
    <groupId>org.drjekyll</groupId>
    <artifactId>adocfmt</artifactId>
    <version>0.4.0</version>
    </dependency>
```

<!-- x-release-please-end -->

On the module path, the jar has the stable module name `org.drjekyll.adocfmt` (`requires org.drjekyll.adocfmt;`).

Build an `AsciidocFormatterConfig` with the desired transformations enabled, then create an `AsciidocFormatter` and call
one of its `format` overloads. The library reads no [configuration file](#configuration-files); only the command line
does.

```java
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.ListBullet;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;

AsciidocFormatterConfig config = AsciidocFormatterConfig.builder()
        .normalizeSetextHeadings(true)
        .collapseConsecutiveBlankLines(true)
        .oneSentencePerLine(true)
        .normalizeBlockDelimiters(true)
        .removeTrailingHeaderEqualsSign(true)
        .removeTrailingWhitespace(true)
        .ensureHeadingBlankLines(true)
        .titleCase(false)
        .normalizeListBullets(false)
        .listBullet(ListBullet.ASTERISK)
        .normalizeOrderedListMarkers(false)
        .ensureSourceDelimiters(false)
        .build();

AsciidocFormatter formatter = new AsciidocFormatter(config);

// Format a string
String formatted = formatter.format("== my title\n\ncontent");

// Format a file (charset is auto-detected and preserved; input that is not text, such as
// binary data or text with control characters other than TAB, LF, VT, FF and CR, throws
// NonTextInputException, a subclass of UnsupportedEncodingException)
Path path = Path.of("my.adoc");
byte[] formattedBytes = formatter.format(Files.readAllBytes(path));

// Format a stream
try (InputStream in = Files.newInputStream(path);
     OutputStream out = Files.newOutputStream(path)) {
    formatter.format(in, out);
}
```

### CLI

```
Usage: adocfmt [OPTION]... [FILE]...
```

Every on/off option also has a negated form: `--no-one-sentence-per-line` switches `--one-sentence-per-line` off.
The older `--one-sentence-per-line=false` form still works.

|                   Option                    |  Default   |                                           Description                                            |
|---------------------------------------------|------------|--------------------------------------------------------------------------------------------------|
| `-c`, `--check`                             | --         | Print a diff and exit 1 if any file would change; leaves files unmodified; not with `-w`         |
| `-w`, `--write`                             | --         | Write formatted content back to files atomically, following symlinks; needs a writable directory |
| `-nsh`, `--normalize-setext-headings`       | `true`     | Convert setext headings to ATX                                                                   |
| `-cbl`, `--collapse-blank-lines`            | `true`     | Collapse consecutive blank lines                                                                 |
| `-ols`, `--one-sentence-per-line`           | `true`     | One sentence per line                                                                            |
| `-nbd`, `--normalize-block-delimiters`      | `true`     | Normalise block delimiters to four characters                                                    |
| `-rthe`, `--remove-trailing-header-equals`  | `true`     | Remove trailing `=` from headings                                                                |
| `-rtrw`, `--remove-trailing-whitespace`     | `true`     | Remove trailing whitespace                                                                       |
| `-ehlb`, `--ensure-heading-blank-lines`     | `true`     | Ensure blank lines around headings                                                               |
| `-ft`, `--format-tables`                    | `true`     | Format AsciiDoc tables                                                                           |
| `-tl`, `--table-layout`                     | `AUTO`     | Table layout (AUTO, EXPANDED, PRESERVE)                                                          |
| `-tmlw`, `--table-max-line-width`           | `120`      | Max line width for tables (minimum 1)                                                            |
| `-tbl`, `--table-blank-lines`               | `ALL`      | Blank lines in tables (NONE, HEADER, ALL, PRESERVE)                                              |
| `-tc`, `--title-case`                       | `false`    | Apply title case to headings                                                                     |
| `-nlb`, `--normalize-list-bullets`          | `false`    | Normalise list bullets to the `--list-bullet`                                                    |
| `--list-bullet`                             | `ASTERISK` | Bullet for `--normalize-list-bullets` (ASTERISK, HYPHEN)                                         |
| `-nolm`, `--normalize-ordered-list-markers` | `false`    | Replace explicit numbers with `.`                                                                |
| `-esd`, `--ensure-source-delimiters`        | `false`    | Add missing `----` delimiters around source blocks                                               |
| `--config`                                  | --         | Read the formatting options from this file only ([Configuration Files](#configuration-files))    |
| `--no-config`                               | --         | Read no configuration file                                                                       |
| `-d`, `--debug`                             | --         | Print stack traces and diagnostic details to stderr                                              |
| `-h`, `--help`                              | --         | Show the help message and exit                                                                   |
| `-V`, `--version`                           | --         | Print version information and exit                                                               |

#### Exit Codes

| Code |                                            Meaning                                             |
|------|------------------------------------------------------------------------------------------------|
| `0`  | Success -- all files processed without error                                                   |
| `1`  | Unformatted files detected (only when `--check` is active)                                     |
| `2`  | Error: usage error, file not found or not readable, I/O error, or an unexpected internal error |

#### Error Messages

Errors go to stderr, one line each, in the GNU format `adocfmt: FILE: message`.
Errors caused by the operating system name the failed operation and the system's reason; standard input is called `(standard input)`:

```
adocfmt: docs/missing.adoc: No such file or directory
adocfmt: docs/locked.adoc: cannot write: Permission denied
adocfmt: (standard input): mixed line endings
```

Where the fix is obvious (mixed line endings, undetectable or unsupported character encoding), one `adocfmt: hint: …`
line follows. An unexpected error is a bug and is reported as such (exit status 2):

```
adocfmt: internal error: IllegalStateException: message
adocfmt: please report this at https://github.com/dheid/adocfmt/issues
```

With `-d`/`--debug`, adocfmt additionally prints stack traces, the configuration files it read and, for each file, the
detected charset. Attach that output to bug reports.

#### Configuration Files

A team can pin its formatting options in a version-controlled `.adocfmt.properties` file, so that the command line,
the pre-commit hook and the GitHub Action format alike. Each line sets one formatting option by its long name without
`--`; on/off options take `true` or `false`, the other options the values of the command line:

```properties
# .adocfmt.properties
title-case = true
one-sentence-per-line = false
table-layout = EXPANDED
table-max-line-width = 100
```

adocfmt reads these files, the most important first:

|  Level  |                                                    File                                                     |
|---------|-------------------------------------------------------------------------------------------------------------|
| project | `.adocfmt.properties` in the working directory or the nearest parent directory that has one                 |
| user    | `$XDG_CONFIG_HOME/adocfmt/adocfmt.properties` (default `~/.config/adocfmt/adocfmt.properties`)              |
| system  | `adocfmt/adocfmt.properties` in the first directory of `$XDG_CONFIG_DIRS` that has one (default `/etc/xdg`) |

The files are merged per option: an option given on the command line wins, then the project file, the user file, the
system file and the built-in default. A missing file is skipped; an empty file changes nothing. `--config=FILE` reads
only `FILE`, `--no-config` reads no file, and `-d`/`--debug` names every file read. A file that cannot be read, a key
that is not a formatting option and an invalid value are errors (exit status 2), and nothing is formatted:

```
adocfmt: /home/me/project/.adocfmt.properties: unknown option 'title-cse'
adocfmt: /home/me/project/.adocfmt.properties: invalid value for 'table-layout': 'WIDE' (expected AUTO, EXPANDED, PRESERVE)
```

The files are the properties format of Java, read as UTF-8: `#` starts a comment, and blanks around `=` do not
matter. Only the command line reads them; the [Java library](#java-library) takes its options from
`AsciidocFormatterConfig` alone.

#### Examples

```bash
# Format a single file in-place
adocfmt -w my.adoc

# Format multiple files in-place
adocfmt -w docs/getting-started.adoc docs/reference.adoc

# Format all .adoc files in a directory tree
find . -name "*.adoc" | xargs adocfmt -w

# Preview formatted output without modifying the file (single file → stdout)
adocfmt my.adoc

# Format stdin to stdout
cat my.adoc | adocfmt

# Check formatting in CI -- prints a diff and exits 1 if any file would change
adocfmt --check docs/*.adoc

# Check all .adoc files in a directory tree in CI
find . -name "*.adoc" | xargs adocfmt --check

# Check only the staged .adoc files (useful in a pre-commit hook)
git diff --cached --name-only --diff-filter=ACM | grep '\.adoc$' | xargs adocfmt --check

# Disable a transformation that is on by default
adocfmt -w --no-one-sentence-per-line my.adoc

# Disable multiple default transformations
adocfmt -w --no-one-sentence-per-line --no-collapse-blank-lines my.adoc

# Enable optional transformations
adocfmt -w --title-case --normalize-list-bullets my.adoc

# Normalise list bullets to hyphens instead of asterisks
adocfmt -w --normalize-list-bullets --list-bullet=HYPHEN my.adoc

# Enable optional transformations using short aliases
adocfmt -w -tc -nlb -nolm -esd my.adoc

# Enable all optional transformations and disable one default
adocfmt -w -tc -nlb -nolm -esd --no-one-sentence-per-line my.adoc
```

## pre-commit

adocfmt can be used as a [pre-commit](https://pre-commit.com/) hook.
Add the following to your `.pre-commit-config.yaml`:

<!-- x-release-please-start-version -->

```yaml
repos:
  - repo: https://github.com/dheid/adocfmt
    rev: v0.4.0
    hooks:
      - id: adocfmt        # formats .adoc/.asciidoc files in place
      - id: adocfmt-check  # CI mode: fails if any file would change
```

<!-- x-release-please-end -->

Use `adocfmt` in a local developer workflow (rewrites files before the commit is
recorded) and `adocfmt-check` in CI (read-only, exits 1 if any file is not
formatted).

**Requirement:** Java 17 or later must be on your `PATH`.
The hook downloads `adocfmt.jar` from the GitHub release on first use and caches
it in `~/.cache/adocfmt/` (or `$XDG_CACHE_HOME/adocfmt/`).
Set the `ADOCFMT_JAR` environment variable to point at a local jar to skip the
download entirely.
The hooks run in the repository root, so a `.adocfmt.properties` there sets their
options ([Configuration Files](#configuration-files)).

## GitHub Actions

adocfmt is available as a reusable composite GitHub Action.
Java is set up automatically — no pre-installed runtime is required in the
calling workflow.

### Check mode (gate a PR)

Fails the job when any `.adoc` or `.asciidoc` file is not formatted.
Directories are walked recursively.

<!-- x-release-please-start-version -->

```yaml
steps:
  - uses: actions/checkout@v6
  - uses: dheid/adocfmt@v0.4.0
    with:
      mode: check    # default — can be omitted
      paths: .       # default — whole repo
```

<!-- x-release-please-end -->

### Write mode (auto-fix)

Formats files in place and leaves the working tree changed.
The action does not commit or open a PR; use a separate step for that,
for example [stefanzweifel/git-auto-commit-action](https://github.com/stefanzweifel/git-auto-commit-action)
or [peter-evans/create-pull-request](https://github.com/peter-evans/create-pull-request).

<!-- x-release-please-start-version -->

```yaml
steps:
  - uses: actions/checkout@v6
  - uses: dheid/adocfmt@v0.4.0
    with:
      mode: write
      paths: docs     # limit to a subdirectory
  # working tree now contains any formatting changes — commit or PR here
```

<!-- x-release-please-end -->

### Inputs

<!-- x-release-please-start-version -->

|   Input   | Default |                               Description                                |
|-----------|---------|--------------------------------------------------------------------------|
| `mode`    | `check` | `check` or `write`                                                       |
| `paths`   | `.`     | Space-separated files or directories; directories are walked recursively |
| `version` | `0.4.0` | adocfmt version to download; override to pin to a specific release       |

<!-- x-release-please-end -->

**Notes:**

- Java 17 is set up via [actions/setup-java](https://github.com/actions/setup-java) (Temurin distribution) as part of the action.
- Only `.adoc` and `.asciidoc` files are selected during directory traversal. Explicitly listed file paths are always processed regardless of extension.
- `paths` is split at spaces and newlines, and globs such as `docs/*.adoc` are expanded. The shell does not interpret anything else: quotes, `~` and `$VAR` are taken literally (use `${{ github.workspace }}` or `${{ env.NAME }}` instead), so a path cannot contain spaces.
- The action downloads the adocfmt jar from the GitHub release on first use. Subsequent runs in the same job reuse the cached jar.
- The action runs in the workspace root, so a `.adocfmt.properties` there sets its formatting options ([Configuration Files](#configuration-files)).

## Spotless (Gradle and Maven)

adocfmt is built into [Spotless](https://github.com/diffplug/spotless), so Gradle and Maven builds can format and
check AsciiDoc files without the CLI. A minimal Gradle setup:

```gradle
spotless {
  asciidoc {
    target 'src/docs/**/*.adoc'
    adocfmt()
  }
}
```

Spotless offers every option of the [Java library](#java-library), with conservative defaults of its own: for
example, one sentence per line and setext heading normalization are off there. The options, their defaults and the
Maven configuration are documented by Spotless:
[Gradle plugin](https://github.com/diffplug/spotless/tree/main/plugin-gradle#asciidoc),
[Maven plugin](https://github.com/diffplug/spotless/tree/main/plugin-maven#asciidoc).

## FAQ

### Why does adocfmt change the syntax of my Jekyll, Antora, Hugo or preprocessor setup?

adocfmt formats plain AsciiDoc. It leaves alone what AsciiDoc itself marks as verbatim or non-content:
[verbatim blocks](#verbatim-blocks), comment blocks and lines, directives (such as `include::` and `ifdef::`),
[YAML front matter](#front-matter) and [formatting off regions](#formatting-off-regions). It does not know the syntax
that other tools put into the running text: Jekyll/Liquid tags, Hugo shortcodes, Antora extensions, or the markers of a
custom preprocessor. Such text is formatted like any other text, so a tag can be re-wrapped or have its spacing
changed.

To keep such syntax safe, put it between the line comments `// adocfmt-off` and `// adocfmt-on`
([Formatting Off Regions](#formatting-off-regions)), or into a passthrough or listing block. If adocfmt breaks a
construct that a widely used tool relies on, [open an issue](https://github.com/dheid/adocfmt/issues) with a minimal
example.

### Why is the output empty when the input is empty?

The invariant "output ends with exactly one newline" applies to every document with content. Empty input and input that
consists only of whitespace produce empty output, without a newline: there is nothing to end.

## Development

### Project Structure

- `core/`: The `adocfmt` library, containing formatting logic and configuration.
- `cli/`: The command-line interface, which builds a shaded (fat) JAR.

### Build

To build the project and run all tests, use the Maven Wrapper (`mvnw.cmd` on Windows), which downloads the pinned Maven version:

```bash
./mvnw clean install
```

### Run

After building, you can run the CLI using the generated fat JAR:

```bash
java -jar cli/target/adocfmt.jar --help
```

To format a file in-place:

```bash
java -jar cli/target/adocfmt.jar -w path/to/file.adoc
```

### Versioning

adocfmt uses Semantic Versioning. Note that any change to formatting output constitutes a breaking change (or at least a minor update), as it will impact `--check` builds in CI/CD pipelines.

Releases are made with [Release Please](https://github.com/googleapis/release-please).
It reads the [Conventional Commits](https://www.conventionalcommits.org/) on `main` and keeps a release PR open.
Merging that PR sets the version, updates [CHANGELOG.md](CHANGELOG.md) and creates the tag and the GitHub release.
The same workflow then publishes to Maven Central, attaches the jar, exe, deb, rpm, SBOM, checksums and their [provenance](#verifying-a-download) to the release and updates the Homebrew formula.
PRs are squash-merged, so the PR title becomes the commit message and the changelog entry:

- `feat:` adds a feature (minor version) and `fix:` fixes a bug (patch version).
- A change to formatting output is breaking, even if it fixes a bug.
  Mark it with `!` after the type (`fix!: …`) or with a `BREAKING CHANGE:` footer that says what changes for `--check` users.
  Before 1.0.0, a breaking change raises the minor version.
- `perf:` and `deps:` are listed in the changelog too; `chore:`, `test:`, `ci:`, `build:`, `docs:`, `refactor:` and `style:` are not.

## Project Info

- **License:** [Apache License, Version 2.0](LICENSE); the licenses of the libraries inside `adocfmt.jar` are in its
  [`META-INF/THIRD-PARTY-NOTICES`](cli/src/main/resources/META-INF/THIRD-PARTY-NOTICES)
- **Author:** Daniel Heid
- **Contributing:** [CONTRIBUTING.md](CONTRIBUTING.md)
- **CLI Guidelines:** [docs/cli-guidelines.md](docs/cli-guidelines.md)
- **Changelog:** [CHANGELOG.md](CHANGELOG.md)
- **Code of Conduct:** [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)

