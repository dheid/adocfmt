# Architecture

Read this before adding a package, a transformer or an option, or when unsure where a class belongs.

## Modules

| Module |   Artifact    |                  Contains                   |            May depend on             |
|--------|---------------|---------------------------------------------|--------------------------------------|
| `core` | `adocfmt`     | The formatting library.                     | ICU4J ([LIBRARIES](LIBRARIES.md)).   |
| `cli`  | `adocfmt-cli` | The `adocfmt` command (shaded jar and exe). | `core`, picocli, ICU4J. Not reverse. |

## Packages

| Package (below `org.drjekyll.adocfmt`) |                                               Contains                                               |
|----------------------------------------|------------------------------------------------------------------------------------------------------|
| (root)                                 | Public API of `core`: `AsciidocFormatter`, its configuration, enums and exceptions.                  |
| `internal`                             | Transformers that look at the whole document, and `FrontMatter`.                                     |
| `internal.block`                       | Block and setext underline detection, verbatim blocks, formatting off regions and `BlockNormalizer`. |
| `internal.line`                        | Transformers that change one line at a time, run by `PerLineTransformer`.                            |
| `internal.setext`                      | Conversion of setext headings to ATX headings.                                                       |
| `cli`                                  | Option parsing, file handling, `--check` diff and error messages (module `cli` only).                |

`internal` packages are not part of the public API.

## Transformer pipeline

`AsciidocFormatter.format` detects the line ending, sets a front matter block aside (`FrontMatter`), replaces the
content of verbatim blocks (`VerbatimBlocks`) and then each `// adocfmt-off` region (`FormattingOffRegions`) by a
placeholder line, runs the enabled transformers on the remaining lines in the order below and puts the regions and
the verbatim content back.

| #  |               Class               | Config field (`AsciidocFormatterConfig`) |                What it does                |
|----|-----------------------------------|------------------------------------------|--------------------------------------------|
| 1  | `SetextHeadingsNormalizer`        | `normalizeSetextHeadings`                | Setext to ATX headings.                    |
| 2  | `SourceDelimiter`                 | `ensureSourceDelimiters`                 | Adds `----` to bare `[source]` blocks.     |
| 3  | `BlockNormalizer`                 | `normalizeBlockDelimiters`               | Four-character delimiters.                 |
| 4  | `TableNormalizer`                 | `formatTables` and the `table…` fields   | Table layout.                              |
| 5  | `PerLineTransformer`, which runs: |                                          |                                            |
| 5a | `TrailingWhitespaceRemover`       | `removeTrailingWhitespace`               | Every line, block content included.        |
| 5b | `TrailingHeaderEqualsSignRemover` | `removeTrailingHeaderEqualsSign`         | `== Title ==` to `== Title`.               |
| 5c | `TitleCaseTransformer`            | `titleCase`                              | Title case (ICU, locale-sensitive).        |
| 6  | `OrderedListMarkerNormalizer`     | `normalizeOrderedListMarkers`            | `1.` to `.`, not in paragraphs.            |
| 7  | `HeadingBlankLinesEnsurer`        | `ensureHeadingBlankLines`                | One blank line around headings.            |
| 8  | `ListBulletsNormalizer`           | `normalizeListBullets`                   | `-` to `*`.                                |
| 9  | `OneSentencePerLineApplier`       | `oneSentencePerLine`                     | One sentence per line.                     |
| 10 | `BlankLinesCollapser`             | `collapseConsecutiveBlankLines`          | Collapses runs of blank lines, everywhere. |

`SectionHeadingMatcher` (ATX heading pattern) and `SetextUnderlineDetector` support these classes. The end of line of
the last line is added after the pipeline.

Known interactions:

- Setext headings are converted first, so that a heading underline is not mistaken for a block delimiter later.
- Source delimiters are added before anything that must skip block content.
- Blank lines around headings are ensured after the per-line transformers; blank lines inside tables are decided by
  `TableNormalizer` (`tableBlankLines`); `BlankLinesCollapser` runs last and removes surplus blank lines that earlier
  steps left.
- `OneSentencePerLineApplier` reflows list items and paragraphs, so it runs after bullets and markers are normalised.

The defaults differ: the CLI switches most options on (see [README](../README.md#usage)), while the builder of the
library enables only `formatTables`.

## Protected regions

Front matter, the content of verbatim blocks and formatting off regions never reach the transformers; they see a
placeholder line that looks like a line comment instead. `FormattingOffRegions` runs after `VerbatimBlocks`, so that
markers inside verbatim blocks stay content. Other delimited blocks are detected by each transformer itself: it feeds every
line to its own `BlockTracker`, which remembers the delimiter character of the open block. Comment lines and
directives are recognised by the transformers that would otherwise join or move them.

Two steps do not skip block content today: `TrailingWhitespaceRemover` and `BlankLinesCollapser`.

## Adding a transformation

1. A class of its own in `internal` (or `internal.line` for a change to single lines), with its own `BlockTracker`.
2. A field in `AsciidocFormatterConfig` with an explicit default, wired into `AsciidocFormatter` at the right place of
   the pipeline.
3. A flag in `TransformationOptions` or `TableOptions` of `cli` ([CLI guidelines](cli-guidelines.md)).
4. A section in [README *Code Style*](../README.md#code-style) and a row in the table above.
5. Fixture pairs in `core/src/test/resources/fixtures/`, written first.

