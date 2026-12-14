package org.drjekyll.adocfmt.internal;

import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/**
 * Collapses runs of more than one consecutive blank line into a single blank line, except in
 * tables.
 *
 * <p>Operates in-place on the list supplied at construction time.
 */
@RequiredArgsConstructor
public class BlankLinesCollapser implements Runnable {

  // PSV, CSV, DSV and nested table delimiters
  private static final Pattern TABLE_DELIMITER = Pattern.compile("[|,:!]={3,}\\s*");

  private final List<String> lines;

  /** Performs the blank-line collapsing transformation. */
  @Override
  public void run() {
    int writeIdx = 0;
    int consecutiveBlank = 0;
    // Blank lines are significant in literal table cells, so tables keep all of theirs
    String openTable = null;
    // Compacting with set() while iterating is safe: it is no structural modification, and it
    // only writes to positions already read.
    for (String line : lines) {
      if (openTable == null && TABLE_DELIMITER.matcher(line).matches()) {
        openTable = line.stripTrailing();
      } else if (openTable != null && openTable.equals(line.stripTrailing())) {
        openTable = null;
      }
      if (line.isBlank() && openTable == null) {
        consecutiveBlank++;
        if (consecutiveBlank <= 1) {
          lines.set(writeIdx++, line);
        }
      } else {
        consecutiveBlank = 0;
        lines.set(writeIdx++, line);
      }
    }
    if (writeIdx < lines.size()) {
      lines.subList(writeIdx, lines.size()).clear();
    }
  }
}
