# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- **Breaking:** `--table-max-line-width` rejects values below `1` with exit status `2` instead of accepting them. A number too large for the option is reported as out of range.
- **Breaking:** error messages now follow the GNU format `adocfmt: FILE: message` and include the operating system's reason, for example `adocfmt: docs/a.adoc: cannot read: Permission denied` instead of `Not readable: docs/a.adoc`. Mixed line endings are reported as `adocfmt: docs/a.adoc: mixed line endings`, and standard input is called `(standard input)`. Scripts that match the old texts must be updated. Exit statuses are unchanged.
- **Breaking:** `--check` no longer prints `Would format <file>`, so scripts that grep for that line will stop matching. Exit codes are unchanged.
- `--check` now prints a diff of each change instead of only `Would format <file>`, in the style of `rustfmt --check`. Each hunk starts with `Diff in <file> at line <n>:`, followed by the removed (`-`) and added (`+`) lines with three lines of context. Removed and added lines are coloured red and green when the output is a terminal.
- One-sentence-per-line now reflows list item text the same way as paragraph text. Before, the list item line was left as is and only the lines after it were reflowed, so a wrapped item ended up half reflowed. A sentence that would start with a list marker (such as `2.`) stays on the line before. This changes the output for documents with multi-line or multi-sentence list items, so `--check` fails on those files until they are reformatted.

### Fixed

- **Breaking:** an unexpected error now exits with status `2` instead of `1`, so it can no longer be mistaken for `--check` finding unformatted files. This covers an unreadable directory found while walking a directory operand (now reported in one line as `adocfmt: <dir>: cannot read directory: Permission denied` instead of a stack trace), internal exceptions and JVM errors such as `StackOverflowError`.
- `--format-tables` no longer deletes table lines that hold no cell, such as the continuation lines of a multi-line cell or preprocessor directives (`ifdef::`, `ifndef::`, `endif::`). Tables with such lines are now left unchanged.
- `--format-tables` no longer deletes continuation text on a line that also starts a new cell, such as `second line` in `second line |Other`. Tables with such lines are now left unchanged. This also covers cells that start with a style or repeat operator the formatter does not parse (such as `h|`, `s|`, `m|` or `2*|`); tables with such cells were rewritten before and are now left unchanged too.

## [0.3.2] - 2026-10-30

### Fixed

- One-sentence-per-line no longer joins callout list items (`<1> …`, `<.> …`) into a single paragraph, which broke their rendering.
- `--normalize-list-bullets` no longer rewrites a `- ` line that continues a paragraph to `* `, which changed the rendered text (#38). A `- ` line is only treated as a bullet where a list can start (after a blank line, heading, block attribute, block title or delimited block) or inside an existing list.

## [0.3.1] - 2026-08-03

### Fixed

- Table normalizer now bails out (leaves table unchanged) when `include::` directives are found inside a table, preventing incorrect formatting of tables that include external content.

## [0.3.0] - 2026-06-04

### Added

- **Table Formatting (on by default):** Support for formatting AsciiDoc tables.
  - Automatically aligns cell content and pipe characters.
  - Supports compact and expanded layouts.
  - Preserves implicit and explicit headers.
  - New configuration options: `formatTables`, `tableLayout`, `tableMaxLineWidth`, and `tableBlankLines` (defaults to `ALL`).
  - Structural bail-out for complex tables (spans, block cells, nested tables, include directives) to guarantee identical rendering.

## [0.2.0] - 2026-06-04

### Added

- Directory arguments are now supported: passing a directory recurses the full tree and processes all `.adoc` and `.asciidoc` files (case-insensitive). Symbolic link directories are not followed. Discovered files are processed in sorted order for reproducible output.
- Explicitly passed file paths bypass extension filtering and are always processed regardless of their extension.

## [0.1.2] - 2026-06-04

### Fixed

- Preserve AsciiDoc hard line breaks: lines ending with ` +` are no longer merged by the one-sentence-per-line transformation.
- Title case transformation now capitalizes the first word after a sentence-ending punctuation mark (`.`, `!`, `?`, `;`) within a heading or block title.
- List bullet normalization no longer converts `-` bullets when the list contains a mix of `-` and `*` bullets.
- Support backticks for code blocks
- Formatter does no longer add blank lines within the document header

## [0.1.1] - 2026-06-04

### Fixed

- Ensure formatted output always ends with exactly one newline.

## [0.1.0] - 2026-06-03

### Added

- Initial release of `adocfmt` core and CLI.
- Opinionated formatting rules for AsciiDoc.
- Idempotence and semantic equivalence testing.
- GitHub Actions CI/CD workflows.

