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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Takes the content of verbatim blocks out of a document and puts it back afterwards, so that no
 * transformation in between can change it.
 *
 * <p>Verbatim blocks are listing ({@code ----}), literal ({@code ....}), passthrough ({@code
 * ++++}), comment ({@code ////}) and backtick fenced blocks, as well as {@code --} and {@code ____}
 * blocks with a verbatim style such as {@code [source]} or {@code [verse]}. Such a block ends at a
 * line identical to its opening delimiter, at the end of an enclosing block or at the end of the
 * document.
 *
 * <p>The content of each block is replaced by a single placeholder line, which looks like a line
 * comment to the transformations.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class VerbatimBlocks {

  private static final String PLACEHOLDER_PREFIX = "//\u0000";

  static final String FENCE = "```";

  private static final Pattern COMPOUND_DELIMITER =
      Pattern.compile("={4,}|\\*{4,}|_{4,}|--|[|,:!]={3,}");

  private static final int DELIMITER_LENGTH = 4;

  private final List<List<String>> contents;

  /**
   * Returns {@code true} if {@code line} stands for the content of a verbatim block.
   *
   * @param line the line to test
   * @return whether the line is a placeholder
   */
  public static boolean isPlaceholder(String line) {
    return line.startsWith(PLACEHOLDER_PREFIX);
  }

  /**
   * Replaces the content of every verbatim block in {@code lines} by a placeholder line.
   *
   * @param lines the lines of the document; modified in place
   * @return the removed content, to be passed back with {@link #restore(List)}
   */
  public static VerbatimBlocks extract(List<String> lines) {
    List<String> result = new ArrayList<>(lines.size());
    List<List<String>> contents = new ArrayList<>();
    Deque<String> enclosing = new ArrayDeque<>();
    int i = 0;
    while (i < lines.size()) {
      if (VerbatimOpenings.opens(lines, i, enclosing)) {
        i = extractBlock(lines, i, enclosing, result, contents);
      } else {
        trackNesting(lines, i, enclosing);
        result.add(lines.get(i));
        i++;
      }
    }
    lines.clear();
    lines.addAll(result);
    return new VerbatimBlocks(contents);
  }

  /**
   * Puts the extracted content back in place of the placeholder lines.
   *
   * @param lines the formatted lines; modified in place
   * @throws IllegalStateException if a placeholder got lost
   */
  public void restore(List<String> lines) {
    List<String> result = new ArrayList<>(lines.size());
    int restored = 0;
    for (String line : lines) {
      if (isPlaceholder(line)) {
        int index = Integer.parseInt(line.substring(PLACEHOLDER_PREFIX.length()).strip());
        result.addAll(contents.get(index));
        restored++;
      } else {
        result.add(line);
      }
    }
    if (restored != contents.size()) {
      throw new IllegalStateException("Lost the content of a verbatim block");
    }
    lines.clear();
    lines.addAll(result);
  }

  /** Extracts the block that opens at {@code start} and returns the index of the next line. */
  private static int extractBlock(
      List<String> lines,
      int start,
      Collection<String> enclosing,
      Collection<String> result,
      List<List<String>> contents) {
    String delimiter = strip(lines, start);
    int end = findEnd(lines, start, enclosing);
    boolean closed = end < lines.size() && closingDelimiter(delimiter).equals(strip(lines, end));
    int next = closed ? end + 1 : end;
    List<String> content = lines.subList(start + 1, end);
    // Shortening the delimiters would end a block early if its content holds the short form
    if (containsShortForm(content, delimiter)) {
      addPlaceholder(result, contents, lines.subList(start, next));
    } else {
      result.add(lines.get(start));
      addPlaceholder(result, contents, content);
      if (closed) {
        result.add(lines.get(end));
      }
    }
    return next;
  }

  private static void trackNesting(List<String> lines, int index, Deque<String> enclosing) {
    String delimiter = strip(lines, index);
    if (delimiter.equals(enclosing.peek())) {
      enclosing.pop();
    } else if (COMPOUND_DELIMITER.matcher(delimiter).matches()
        && (!enclosing.isEmpty() || !VerbatimOpenings.isSetextUnderline(lines, index))) {
      enclosing.push(delimiter);
    }
  }

  private static void addPlaceholder(
      Collection<String> result, List<List<String>> contents, List<String> content) {
    if (!content.isEmpty()) {
      result.add(PLACEHOLDER_PREFIX + contents.size());
      contents.add(List.copyOf(content));
    }
  }

  private static int findEnd(List<String> lines, int start, Collection<String> enclosing) {
    String closing = closingDelimiter(strip(lines, start));
    int end = start + 1;
    while (end < lines.size()
        && !closing.equals(strip(lines, end))
        && !enclosing.contains(strip(lines, end))) {
      end++;
    }
    return end;
  }

  private static String closingDelimiter(String openingDelimiter) {
    return openingDelimiter.startsWith(FENCE) ? FENCE : openingDelimiter;
  }

  private static boolean containsShortForm(Collection<String> content, String delimiter) {
    if (delimiter.startsWith(FENCE) || delimiter.length() <= DELIMITER_LENGTH) {
      return false;
    }
    String shortForm = delimiter.substring(0, DELIMITER_LENGTH);
    return content.stream().anyMatch(line -> shortForm.equals(AsciiWhitespace.stripTrailing(line)));
  }

  private static String strip(List<String> lines, int index) {
    return AsciiWhitespace.stripTrailing(lines.get(index));
  }
}
