package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;

/** Formats AsciiDoc tables. */
@RequiredArgsConstructor
public class TableNormalizer implements Runnable {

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

  /** Formats the table that starts at {@code start} and returns the index of its last line. */
  private int processTable(int start) {
    int end = findClosingDelimiter(start);
    if (end >= lines.size()) {
      return start; // Unclosed table, skip
    }
    List<String> tableLines = new ArrayList<>(lines.subList(start, end + 1));
    if (UnsupportedTables.isUnsupported(tableLines)) {
      return end;
    }
    List<String> formatted =
        new TableRenderer(config).render(tableLines, TableAttributes.readFrom(lines, start));
    if (formatted.isEmpty()) {
      return end;
    }
    replace(start, tableLines.size(), formatted);
    return start + formatted.size() - 1;
  }

  private int findClosingDelimiter(int start) {
    BlockTracker tableTracker = new BlockTracker();
    tableTracker.open(lines.get(start));
    int end = start + 1;
    while (end < lines.size() && tableTracker.tryClose(lines.get(end)) == null) {
      end++;
    }
    return end;
  }

  private void replace(int start, int originalSize, List<String> replacement) {
    for (int i = 0; i < Math.min(originalSize, replacement.size()); i++) {
      lines.set(start + i, replacement.get(i));
    }
    if (replacement.size() > originalSize) {
      lines.addAll(start + originalSize, replacement.subList(originalSize, replacement.size()));
    } else {
      lines.subList(start + replacement.size(), start + originalSize).clear();
    }
  }
}
