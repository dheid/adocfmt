/*
 * Copyright 2026 Daniel Heid
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.drjekyll.adocfmt.internal.block;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Takes the regions between {@code // adocfmt-off} and {@code // adocfmt-on} comment lines out of a
 * document and puts them back afterwards, so that no transformation in between can change them.
 *
 * <p>A region includes both marker lines. Without an {@code adocfmt-on} line it reaches to the end
 * of the document. Run it after {@link VerbatimBlocks#extract(List)}, so that markers inside
 * verbatim blocks are content, not markers.
 *
 * <p>Each region is replaced by a single placeholder line, which looks like a line comment to the
 * transformations.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class FormattingOffRegions {

  private static final String PLACEHOLDER_PREFIX = "//\u0001";

  private static final Pattern OFF = Pattern.compile("//[ \\t]*adocfmt-off[ \\t]*");

  private static final Pattern ON = Pattern.compile("//[ \\t]*adocfmt-on[ \\t]*");

  private final List<List<String>> regions;

  /**
   * Returns {@code true} if {@code line} stands for a region that is not to be formatted.
   *
   * @param line the line to test
   * @return whether the line is a placeholder
   */
  public static boolean isPlaceholder(String line) {
    return line.startsWith(PLACEHOLDER_PREFIX);
  }

  /**
   * Replaces every region in {@code lines} by a placeholder line.
   *
   * @param lines the lines of the document; modified in place
   * @return the removed regions, to be passed back with {@link #restore(List)}
   */
  public static FormattingOffRegions extract(List<String> lines) {
    List<String> result = new ArrayList<>(lines.size());
    List<List<String>> regions = new ArrayList<>();
    int i = 0;
    while (i < lines.size()) {
      if (OFF.matcher(lines.get(i)).matches()) {
        int next = findNext(lines, i);
        result.add(PLACEHOLDER_PREFIX + regions.size());
        regions.add(List.copyOf(lines.subList(i, next)));
        i = next;
      } else {
        result.add(lines.get(i));
        i++;
      }
    }
    lines.clear();
    lines.addAll(result);
    return new FormattingOffRegions(regions);
  }

  /**
   * Puts the extracted regions back in place of the placeholder lines.
   *
   * @param lines the formatted lines; modified in place
   * @throws IllegalStateException if a placeholder got lost
   */
  public void restore(List<String> lines) {
    List<String> result = new ArrayList<>(lines.size());
    int restored = 0;
    for (String line : lines) {
      if (isPlaceholder(line)) {
        result.addAll(regions.get(Integer.parseInt(line.substring(PLACEHOLDER_PREFIX.length()))));
        restored++;
      } else {
        result.add(line);
      }
    }
    if (restored != regions.size()) {
      throw new IllegalStateException("Lost a region that is not to be formatted");
    }
    lines.clear();
    lines.addAll(result);
  }

  /** Returns the index of the line after the region that starts at {@code start}. */
  private static int findNext(List<String> lines, int start) {
    int end = start + 1;
    while (end < lines.size() && !ON.matcher(lines.get(end)).matches()) {
      end++;
    }
    return Math.min(end + 1, lines.size());
  }
}
