package org.drjekyll.adocfmt.internal;

import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;
import org.jspecify.annotations.Nullable;

/** Groups the lines of one table into rows and comment lines. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class TableParser {

  private final int columnCountHint;
  private final ParsedTable table = new ParsedTable();
  private @Nullable TableRow currentRow;

  /**
   * Parses the table.
   *
   * @param tableLines the lines of the table, including both delimiters
   * @param columnCountHint the number of columns the attributes declare, or {@code 0} if unknown
   */
  static ParsedTable parse(List<String> tableLines, int columnCountHint) {
    TableParser parser = new TableParser(columnCountHint);
    tableLines.subList(1, tableLines.size() - 1).forEach(parser::accept);
    parser.endRow();
    return parser.table;
  }

  private void accept(String line) {
    String trimmed = line.trim();
    if (AsciiWhitespace.isBlank(trimmed)) {
      acceptBlankLine();
    } else if (trimmed.startsWith("//")) {
      endRow();
      table.getElements().add(new TableCommentLine(line));
    } else {
      acceptCells(line, trimmed);
    }
  }

  // A blank line is purely cosmetic: it only ends the current row once that row already holds a
  // full set of cells. Otherwise a row spread across multiple physical lines (with cosmetic blank
  // lines in between) would get split apart.
  private void acceptBlankLine() {
    if (currentRow != null
        && (columnCountHint <= 0 || currentRow.getCells().size() >= columnCountHint)) {
      endRow();
      if (table.rows().size() == 1) {
        table.setImplicitHeader(true);
      }
    }
  }

  private void acceptCells(String line, String trimmed) {
    List<TableCell> cells = TableCells.parse(line);
    if (cells.isEmpty()) {
      return;
    }
    TableRow row = currentRow;
    if (row == null || startsNewRow(row, line, trimmed)) {
      endRow();
      row = new TableRow();
      currentRow = row;
    } else {
      row.setMultiline(true);
    }
    row.getCells().addAll(cells);
  }

  private boolean startsNewRow(TableRow row, String line, String trimmed) {
    if (columnCountHint > 0) {
      return row.getCells().size() >= columnCountHint;
    }
    return trimmed.startsWith("|")
        || (TableCells.isSpecifierChar(trimmed.charAt(0)) && line.contains("|"));
  }

  private void endRow() {
    if (currentRow != null) {
      table.getElements().add(currentRow);
      currentRow = null;
    }
  }
}
