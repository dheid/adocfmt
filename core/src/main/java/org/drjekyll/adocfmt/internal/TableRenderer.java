package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.TableBlankLines;
import org.drjekyll.adocfmt.TableLayout;

/** Writes a parsed table in the configured layout. */
@RequiredArgsConstructor
final class TableRenderer {

  private final AsciidocFormatterConfig config;

  /**
   * Returns the formatted lines of a table, or an empty list if it has no cells.
   *
   * @param tableLines the lines of the table, including both delimiters
   * @param attributes what the attribute line of the table says
   */
  List<String> render(List<String> tableLines, TableAttributes attributes) {
    ParsedTable table = TableParser.parse(tableLines, attributes.columnCountHint());
    List<TableRow> rows = table.rows();
    int columnCount = rows.stream().mapToInt(row -> row.getCells().size()).max().orElse(0);
    if (columnCount == 0) {
      return List.of();
    }

    ColumnWidths widths = ColumnWidths.measure(rows, columnCount);
    TableLayout layout = chooseLayout(rows, widths, attributes.hasColumns());

    List<String> result = new ArrayList<>();
    result.add(tableLines.get(0));
    List<TableElement> elements = table.getElements();
    int rowIndex = 0;
    int cellCount = 0;
    for (int i = 0; i < elements.size(); i++) {
      if (elements.get(i) instanceof TableCommentLine commentLine) {
        result.add(commentLine.content());
        continue;
      }
      TableRow row = (TableRow) elements.get(i);
      appendRow(result, row, layout, widths);
      cellCount += row.getCells().size();
      // An explicit header row can be spread across multiple source lines (one cell per line).
      // As long as its cells are incomplete, a blank line would split the header row itself.
      boolean headerStillOpen = attributes.explicitHeader() && cellCount < columnCount;
      if (!headerStillOpen
          && hasRow(elements.subList(i + 1, elements.size()))
          && wantsBlankLine(table, attributes, rowIndex)) {
        result.add("");
      }
      rowIndex++;
    }
    result.add(tableLines.get(tableLines.size() - 1));
    return List.copyOf(result);
  }

  private TableLayout chooseLayout(List<TableRow> rows, ColumnWidths widths, boolean hasColumns) {
    TableLayout layout = config.getTableLayout();
    if (layout == TableLayout.AUTO) {
      boolean tooWide =
          widths.maxRowWidth(rows) > config.getTableMaxLineWidth()
              || rows.stream().anyMatch(TableRow::isMultiline);
      layout = tooWide ? TableLayout.EXPANDED : TableLayout.AUTO;
    }
    // Golden Rule: don't change semantics
    return layout == TableLayout.EXPANDED && !hasColumns ? TableLayout.AUTO : layout;
  }

  private static void appendRow(
      List<String> result, TableRow row, TableLayout layout, ColumnWidths widths) {
    if (layout == TableLayout.EXPANDED) {
      for (TableCell cell : row.getCells()) {
        result.add(cell.specifier() + "| " + cell.content());
      }
    } else {
      result.add(widths.formatCompactRow(row));
    }
  }

  private static boolean hasRow(List<TableElement> elements) {
    return elements.stream().anyMatch(TableRow.class::isInstance);
  }

  private boolean wantsBlankLine(ParsedTable table, TableAttributes attributes, int rowIndex) {
    if (!attributes.explicitHeader() && rowIndex == 0) {
      return table.isImplicitHeader();
    }
    TableBlankLines blankLines = config.getTableBlankLines();
    return blankLines == TableBlankLines.ALL
        || (blankLines == TableBlankLines.HEADER && rowIndex == 0);
  }
}
