package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.TableBlankLines;
import org.drjekyll.adocfmt.TableLayout;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;

/** Formats AsciiDoc tables. */
@RequiredArgsConstructor
public class TableNormalizer implements Runnable {

  private static final Pattern TITLE_PATTERN = Pattern.compile("^\\..*\\s*$");
  private static final Pattern COLS_ATTRIBUTE_PATTERN =
      Pattern.compile("cols\\s*=\\s*\"([^\"]*)\"");

  private final List<String> lines;
  private final AsciidocFormatterConfig config;

  @Override
  public void run() {
    BlockTracker bt = new BlockTracker();
    int i = 0;
    while (i < lines.size()) {
      String line = lines.get(i);
      // The last line handled here: a table is formatted as a whole.
      int last = i;
      if (bt.isOpen()) {
        bt.tryClose(line);
      } else if (BlockDelimiter.isBlockDelimiter(line)) {
        if (BlockDelimiter.isTableDelimiter(line)) {
          last = processTable(i);
        } else {
          bt.open(line);
        }
      }
      i = last + 1;
    }
  }

  private int processTable(int startIndex) {
    int start = startIndex;
    int end = start + 1;
    BlockTracker tableTracker = new BlockTracker();
    tableTracker.open(lines.get(start));
    while (end < lines.size()) {
      String line = lines.get(end);
      if (tableTracker.tryClose(line) != null) {
        break;
      }
      end++;
    }

    if (end >= lines.size()) {
      return start; // Unclosed table, skip
    }

    List<String> tableLines = new ArrayList<>(lines.subList(start, end + 1));
    if (shouldBailOut(tableLines)) {
      return end;
    }
    // Header preservation invariant detection
    boolean explicitHeader = false;
    boolean hasCols = false;
    int numColsHint = 0;
    if (start > 0) {
      int p = start - 1;
      if (p >= 0 && TITLE_PATTERN.matcher(lines.get(p)).matches()) {
        p--;
      }
      if (p >= 0) {
        String attrLine = lines.get(p);
        if (attrLine.matches("^\\[.*\\]\\s*$")) {
          if (attrLine.contains("header")) {
            explicitHeader = true;
          }
          if (attrLine.contains("cols=")) {
            hasCols = true;
            numColsHint = extractNumCols(attrLine);
          }
        }
      }
    }

    List<String> formattedTable = formatTable(tableLines, explicitHeader, hasCols, numColsHint);
    if (!formattedTable.isEmpty()) {
      int originalSize = end - start + 1;
      for (int i = 0; i < Math.min(originalSize, formattedTable.size()); i++) {
        lines.set(start + i, formattedTable.get(i));
      }
      if (formattedTable.size() > originalSize) {
        lines.addAll(
            start + originalSize, formattedTable.subList(originalSize, formattedTable.size()));
      } else if (formattedTable.size() < originalSize) {
        for (int i = 0; i < originalSize - formattedTable.size(); i++) {
          lines.remove(start + formattedTable.size());
        }
      }
      return start + formattedTable.size() - 1;
    }

    return end;
  }

  private static boolean shouldBailOut(List<String> tableLines) {
    String openDelim = tableLines.get(0);
    if (openDelim.startsWith(",==") || openDelim.startsWith(":==")) {
      return true;
    }

    Pattern spanOrBlockPattern = Pattern.compile("(?:^|\\|)\\s*(?:\\d*\\.?\\d+\\+|a)\\|");
    for (int i = 1; i < tableLines.size() - 1; i++) {
      String line = tableLines.get(i);
      if (line.contains("!===")) {
        return true;
      }
      if (line.trim().startsWith("include::")) {
        return true;
      }
      if (spanOrBlockPattern.matcher(line).find()) {
        return true;
      }
      // Text before a line's first cell (cell continuation text, preprocessor directive) would
      // be dropped by parseTable, so leave such tables untouched.
      String trimmed = line.trim();
      if (!trimmed.isBlank() && !trimmed.startsWith("//") && hasTextBeforeFirstCell(line)) {
        return true;
      }
    }

    return false;
  }

  private static int extractNumCols(String attrLine) {
    Matcher matcher = COLS_ATTRIBUTE_PATTERN.matcher(attrLine);
    if (!matcher.find()) {
      return 0;
    }
    String colsSpec = matcher.group(1);
    if (colsSpec.isBlank()) {
      return 0;
    }
    return colsSpec.split(",").length;
  }

  private List<String> formatTable(
      List<String> tableLines, boolean explicitHeader, boolean hasCols, int numColsHint) {
    ParsedTable table = parseTable(tableLines, numColsHint);
    if (table.getElements().isEmpty()) {
      return List.of();
    }

    List<TableRow> rows = table.rows();
    int numCols = rows.stream().mapToInt(r -> r.getCells().size()).max().orElse(0);
    if (numCols == 0) {
      return List.of();
    }

    int[] colWidths = new int[numCols];
    int[] specWidths = new int[numCols];
    for (TableRow row : rows) {
      for (int i = 0; i < row.getCells().size(); i++) {
        TableCell cell = row.getCells().get(i);
        colWidths[i] =
            Math.max(colWidths[i], cell.content().codePointCount(0, cell.content().length()));
        specWidths[i] = Math.max(specWidths[i], cell.specifier().length());
      }
    }

    TableLayout layout = config.getTableLayout();
    if (layout == TableLayout.AUTO) {
      int maxRowWidth = 0;
      for (TableRow row : rows) {
        int rowWidth = 0;
        for (int i = 0; i < row.getCells().size(); i++) {
          rowWidth += specWidths[i] + 2 + colWidths[i]; // [spec]| space content
          if (i < row.getCells().size() - 1) {
            rowWidth += 1; // gap
          }
        }
        maxRowWidth = Math.max(maxRowWidth, rowWidth);
      }
      boolean anyRowSpansMultipleLines = rows.stream().anyMatch(TableRow::isMultiline);
      if ((maxRowWidth > config.getTableMaxLineWidth() || anyRowSpansMultipleLines) && hasCols) {
        layout = TableLayout.EXPANDED;
      } else {
        layout = TableLayout.AUTO;
      }
    }

    if (layout == TableLayout.EXPANDED && !hasCols) {
      layout = TableLayout.AUTO; // Golden Rule: don't change semantics
    }

    List<String> result = new ArrayList<>();
    result.add(tableLines.get(0));

    int rowIndex = 0;
    boolean headerPhaseActive = explicitHeader;
    int headerCellsAccumulated = 0;
    for (int i = 0; i < table.getElements().size(); i++) {
      TableElement element = table.getElements().get(i);
      if (element instanceof TableCommentLine commentLine) {
        result.add(commentLine.content());
        continue;
      }

      TableRow row = (TableRow) element;
      if (layout == TableLayout.EXPANDED) {
        for (TableCell cell : row.getCells()) {
          result.add(cell.specifier() + "| " + cell.content());
        }
      } else {
        result.add(formatCompactRow(row, colWidths, specWidths));
      }

      // An explicit header row can be spread across multiple source lines (one cell per
      // line). While the accumulated cell count hasn't reached numCols yet, the header is
      // still "open" and the blank line that would normally follow this row must be
      // suppressed since it would otherwise split the header row itself.
      boolean headerStillOpenAfterThisRow = false;
      if (headerPhaseActive) {
        headerCellsAccumulated += row.getCells().size();
        if (headerCellsAccumulated < numCols) {
          headerStillOpenAfterThisRow = true;
        } else {
          headerPhaseActive = false;
        }
      }

      if (rowIndex < rows.size() - 1) {
        boolean nextIsRow = false;
        for (int k = i + 1; k < table.getElements().size(); k++) {
          if (table.getElements().get(k) instanceof TableRow) {
            nextIsRow = true;
            break;
          }
        }

        if (nextIsRow) {
          boolean shouldAddBlankLine = false;
          if (config.getTableBlankLines() == TableBlankLines.ALL) {
            shouldAddBlankLine = true;
          } else if (config.getTableBlankLines() == TableBlankLines.HEADER && rowIndex == 0) {
            shouldAddBlankLine = true;
          }

          if (!explicitHeader && rowIndex == 0) {
            shouldAddBlankLine = table.isImplicitHeader();
          }

          if (headerStillOpenAfterThisRow) {
            shouldAddBlankLine = false;
          }

          if (shouldAddBlankLine) {
            result.add("");
          }
        }
      }
      rowIndex++;
    }

    result.add(tableLines.get(tableLines.size() - 1));
    return List.copyOf(result);
  }

  private static String formatCompactRow(TableRow row, int[] colWidths, int[] specWidths) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < row.getCells().size(); i++) {
      TableCell cell = row.getCells().get(i);

      // Reserving space for specifiers to align pipes
      int specPadding = specWidths[i] - cell.specifier().length();
      sb.append(" ".repeat(specPadding)).append(cell.specifier()).append("| ");

      int currentWidth = cell.content().codePointCount(0, cell.content().length());
      int padding = colWidths[i] - currentWidth;

      if (cell.specifier().contains("^")) {
        int left = padding / 2;
        int right = padding - left;
        sb.append(" ".repeat(left)).append(cell.content()).append(" ".repeat(right));
      } else if (cell.specifier().contains(">")) {
        sb.append(" ".repeat(padding)).append(cell.content());
      } else {
        sb.append(cell.content()).append(" ".repeat(padding));
      }

      if (i < row.getCells().size() - 1) {
        sb.append(' ');
      }
    }
    return sb.toString();
  }

  private static ParsedTable parseTable(List<String> tableLines, int numColsHint) {
    ParsedTable table = new ParsedTable();
    TableRow currentRow = null;
    int linesContributedToCurrentRow = 0;

    for (int i = 1; i < tableLines.size() - 1; i++) {
      String line = tableLines.get(i);
      String trimmed = line.trim();

      if (trimmed.isBlank()) {
        // A blank line is purely cosmetic: it only ends the current row once that row
        // already holds a full set of cells. Otherwise a row spread across multiple
        // physical lines (with cosmetic blank lines in between) would get split apart.
        if (currentRow != null
            && (numColsHint <= 0 || currentRow.getCells().size() >= numColsHint)) {
          table.getElements().add(currentRow);
          if (table.rows().size() == 1) {
            table.setImplicitHeader(true);
          }
          currentRow = null;
          linesContributedToCurrentRow = 0;
        }
        continue;
      }

      if (trimmed.startsWith("//")) {
        if (currentRow != null) {
          table.getElements().add(currentRow);
          currentRow = null;
          linesContributedToCurrentRow = 0;
        }
        table.getElements().add(new TableCommentLine(line));
        continue;
      }

      List<TableCell> cellsInLine = parseCells(line);
      if (cellsInLine.isEmpty()) {
        continue;
      }

      boolean startsWithCellStart =
          trimmed.startsWith("|")
              || (!trimmed.isEmpty() && isSpecifierChar(trimmed.charAt(0)) && line.contains("|"));

      if (currentRow == null
          || (numColsHint > 0
              ? currentRow.getCells().size() >= numColsHint
              : startsWithCellStart)) {
        if (currentRow != null) {
          table.getElements().add(currentRow);
        }
        currentRow = new TableRow();
        linesContributedToCurrentRow = 0;
      }
      currentRow.getCells().addAll(cellsInLine);
      linesContributedToCurrentRow++;
      if (linesContributedToCurrentRow > 1) {
        currentRow.setMultiline(true);
      }
    }
    if (currentRow != null) {
      table.getElements().add(currentRow);
    }
    return table;
  }

  private static List<TableCell> parseCells(String line) {
    String normalizedLine = line.replace('\t', ' ').stripTrailing();
    List<TableCell> cells = new ArrayList<>();
    int pos = 0;
    while (pos < normalizedLine.length()) {
      int pipePos = findNextUnescapedPipe(normalizedLine, pos);
      if (pipePos == -1) {
        break;
      }

      int specStart = pipePos - 1;
      while (specStart >= 0 && isSpecifierChar(normalizedLine.charAt(specStart))) {
        if (specStart > 0 && normalizedLine.charAt(specStart - 1) == '|') {
          break;
        }
        specStart--;
      }
      String specifier = normalizedLine.substring(specStart + 1, pipePos).trim();

      int nextPipePos = findNextUnescapedPipe(normalizedLine, pipePos + 1);
      int contentEnd;
      if (nextPipePos == -1) {
        contentEnd = normalizedLine.length();
        pos = normalizedLine.length();
      } else {
        int nextSpecStart = nextPipePos - 1;
        while (nextSpecStart >= pipePos + 1
            && isSpecifierChar(normalizedLine.charAt(nextSpecStart))) {
          nextSpecStart--;
        }
        contentEnd = nextSpecStart + 1;
        pos = nextPipePos;
      }

      String content = normalizedLine.substring(pipePos + 1, contentEnd).trim();
      cells.add(new TableCell(specifier, content));
    }
    return cells;
  }

  private static boolean hasTextBeforeFirstCell(String line) {
    int pipePos = findNextUnescapedPipe(line, 0);
    return pipePos == -1
        || !line.substring(0, pipePos).trim().chars().allMatch(c -> isSpecifierChar((char) c));
  }

  private static int findNextUnescapedPipe(String line, int start) {
    for (int i = start; i < line.length(); i++) {
      if (line.charAt(i) == '|' && (i == 0 || line.charAt(i - 1) != '\\')) {
        return i;
      }
    }
    return -1;
  }

  private static boolean isSpecifierChar(char c) {
    return "<>=^.".indexOf(c) >= 0;
  }
}
