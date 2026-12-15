package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/** Splits the source lines of a table into cells. */
final class TableCells {

  private TableCells() {}

  /** Returns the cells that start in {@code line}. */
  static List<TableCell> parse(String line) {
    String normalizedLine = AsciiWhitespace.stripTrailing(line.replace('\t', ' '));
    List<TableCell> cells = new ArrayList<>();
    int position = 0;
    while (position < normalizedLine.length()) {
      int pipe = findNextUnescapedPipe(normalizedLine, position);
      if (pipe == -1) {
        break;
      }
      String specifier =
          normalizedLine.substring(specifierStart(normalizedLine, pipe), pipe).trim();
      int nextPipe = findNextUnescapedPipe(normalizedLine, pipe + 1);
      int contentEnd =
          nextPipe == -1 ? normalizedLine.length() : contentEnd(normalizedLine, pipe, nextPipe);
      position = nextPipe == -1 ? normalizedLine.length() : nextPipe;
      cells.add(new TableCell(specifier, normalizedLine.substring(pipe + 1, contentEnd).trim()));
    }
    return cells;
  }

  /** Returns whether {@code line} has text before its first cell that is no cell specifier. */
  static boolean hasTextBeforeFirstCell(String line) {
    int pipe = findNextUnescapedPipe(line, 0);
    return pipe == -1
        || !line.substring(0, pipe).trim().chars().allMatch(c -> isSpecifierChar((char) c));
  }

  static boolean isSpecifierChar(char c) {
    return "<>=^.".indexOf(c) >= 0;
  }

  /** Returns where the specifier of the cell at {@code pipe} starts. */
  private static int specifierStart(String line, int pipe) {
    int start = pipe - 1;
    while (start >= 0 && isSpecifierChar(line.charAt(start))) {
      if (start > 0 && line.charAt(start - 1) == '|') {
        break;
      }
      start--;
    }
    return start + 1;
  }

  /** Returns where the content of a cell ends: before the specifier of the next cell. */
  private static int contentEnd(String line, int pipe, int nextPipe) {
    int end = nextPipe - 1;
    while (end >= pipe + 1 && isSpecifierChar(line.charAt(end))) {
      end--;
    }
    return end + 1;
  }

  private static int findNextUnescapedPipe(String line, int start) {
    for (int i = start; i < line.length(); i++) {
      if (line.charAt(i) == '|' && (i == 0 || line.charAt(i - 1) != '\\')) {
        return i;
      }
    }
    return -1;
  }
}
