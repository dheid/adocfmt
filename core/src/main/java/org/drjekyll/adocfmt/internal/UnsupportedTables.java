package org.drjekyll.adocfmt.internal;

import java.util.List;
import java.util.regex.Pattern;

/** Recognises the tables that are left untouched because parsing them would lose information. */
final class UnsupportedTables {

  private static final Pattern SPAN_OR_BLOCK_PATTERN =
      Pattern.compile("(?:^|\\|)\\s*(?:\\d*\\.?\\d+\\+|a)\\|");

  private UnsupportedTables() {}

  /** Returns whether the table, given with both delimiters, must not be formatted. */
  static boolean isUnsupported(List<String> tableLines) {
    String openDelimiter = tableLines.get(0);
    return openDelimiter.startsWith(",==")
        || openDelimiter.startsWith(":==")
        || tableLines.subList(1, tableLines.size() - 1).stream()
            .anyMatch(UnsupportedTables::isUnsupportedLine);
  }

  private static boolean isUnsupportedLine(String line) {
    String trimmed = line.trim();
    // Text before a line's first cell (cell continuation text, preprocessor directive) would be
    // dropped by the parser.
    return line.contains("!===")
        || trimmed.startsWith("include::")
        || SPAN_OR_BLOCK_PATTERN.matcher(line).find()
        || (!trimmed.isBlank()
            && !trimmed.startsWith("//")
            && TableCells.hasTextBeforeFirstCell(line));
  }
}
