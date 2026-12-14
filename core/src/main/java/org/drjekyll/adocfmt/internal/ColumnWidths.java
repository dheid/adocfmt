package org.drjekyll.adocfmt.internal;

import java.util.List;

/** The widths of the columns of one table, used to align compact rows. */
final class ColumnWidths {

  private final int[] contents;
  private final int[] specifiers;

  private ColumnWidths(int columnCount) {
    contents = new int[columnCount];
    specifiers = new int[columnCount];
  }

  static ColumnWidths measure(List<TableRow> rows, int columnCount) {
    ColumnWidths widths = new ColumnWidths(columnCount);
    rows.forEach(widths::include);
    return widths;
  }

  private void include(TableRow row) {
    for (int i = 0; i < row.getCells().size(); i++) {
      TableCell cell = row.getCells().get(i);
      contents[i] = Math.max(contents[i], length(cell.content()));
      specifiers[i] = Math.max(specifiers[i], cell.specifier().length());
    }
  }

  /** Returns the width of the widest row written on one line. */
  int maxRowWidth(List<TableRow> rows) {
    return rows.stream().mapToInt(this::rowWidth).max().orElse(0);
  }

  private int rowWidth(TableRow row) {
    int cellCount = row.getCells().size();
    int width = Math.max(0, cellCount - 1); // gaps
    for (int i = 0; i < cellCount; i++) {
      width += specifiers[i] + 2 + contents[i]; // [spec]| space content
    }
    return width;
  }

  /** Writes all cells of {@code row} on one line, with the pipes aligned. */
  String formatCompactRow(TableRow row) {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < row.getCells().size(); i++) {
      TableCell cell = row.getCells().get(i);
      // Reserving space for specifiers to align pipes
      int specifierPadding = specifiers[i] - cell.specifier().length();
      result.append(" ".repeat(specifierPadding)).append(cell.specifier()).append("| ");
      appendAligned(result, cell, contents[i] - length(cell.content()));
      if (i < row.getCells().size() - 1) {
        result.append(' ');
      }
    }
    return result.toString();
  }

  private static void appendAligned(StringBuilder result, TableCell cell, int padding) {
    int left = 0;
    if (cell.specifier().contains("^")) {
      left = padding / 2;
    } else if (cell.specifier().contains(">")) {
      left = padding;
    }
    result.append(" ".repeat(left)).append(cell.content()).append(" ".repeat(padding - left));
  }

  private static int length(String content) {
    return content.codePointCount(0, content.length());
  }
}
