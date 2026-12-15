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
package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.block.SetextUnderlineDetector;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Reflows paragraph text so that each sentence occupies exactly one line.
 *
 * <p>Consecutive non-blank, non-special lines are joined into a single paragraph string and then
 * split at sentence boundaries. Common English and German abbreviations are recognised to avoid
 * spurious splits. A list item is reflowed like a paragraph whose first line starts with the list
 * marker. Lines inside delimited blocks, headings, and other structural AsciiDoc elements are
 * passed through unchanged.
 *
 * <p>Template tags ({@link TemplateTags}) are kept intact: no line break is inserted inside one and
 * its text is not changed. A paragraph with a tag that spans several lines is left unchanged.
 */
@RequiredArgsConstructor
public class OneSentencePerLineApplier implements Runnable {
  private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");
  private static final Pattern DESCRIPTION_LIST =
      Pattern.compile("^[a-zA-Z0-9_]+[a-zA-Z0-9_\t ]+(:{2,4}|;;)[a-zA-Z0-9_\t ]*$");
  // Mirrors Asciidoctor's CalloutListRx.
  private static final Pattern CALLOUT_LIST = Pattern.compile("^<(\\d+|\\.)>[ \t]+\\S");
  // A list marker and the whitespace after it, as in "* ", "** ", ". ", "- " or "1. ".
  private static final Pattern LIST_ITEM_MARKER =
      Pattern.compile("^(?:\\*{1,5}|\\.{1,5}|-|\\d+\\.)[ \t]+");
  // First characters of headings, attribute lines, table rows and indented (literal) lines.
  private static final String SPECIAL_LINE_STARTS = "=[| \t";
  private static final Pattern ORDERED_LIST_ITEM = Pattern.compile("\\p{Nd}+\\.[ \t]");
  private static final Pattern BLOCK_MACRO_OR_TERM = Pattern.compile("[a-zA-Z0-9_]+::");
  private static final Pattern CHECKLIST_BOX = Pattern.compile("^\\[[ xX*]][ \t]");

  private final List<String> lines;

  /** Performs the one-sentence-per-line transformation. */
  @Override
  public void run() {
    Collection<String> result = new ArrayList<>(lines.size());
    List<String> paragraphBuffer = new ArrayList<>();
    BlockTracker bt = new BlockTracker();

    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);

      if (bt.isOpen()) {
        result.add(line);
        bt.tryClose(line);
        continue;
      }

      if (BlockDelimiter.isBlockDelimiter(line)) {
        flushParagraph(paragraphBuffer, result);
        result.add(line);
        bt.open(line);
        continue;
      }

      if (i + 1 < lines.size()
          && SetextUnderlineDetector.detectSetextUnderline(line, lines.get(i + 1)) != null) {
        flushParagraph(paragraphBuffer, result);
        result.add(line);
        result.add(lines.get(i + 1));
        i++;
        continue;
      }

      if (isReflowableListItem(line)) {
        flushParagraph(paragraphBuffer, result);
        paragraphBuffer.add(line);
        continue;
      }

      if (AsciiWhitespace.isBlank(line) || isSpecialLine(line)) {
        flushParagraph(paragraphBuffer, result);
        result.add(line);
        continue;
      }

      paragraphBuffer.add(line);
    }

    flushParagraph(paragraphBuffer, result);
    lines.clear();
    lines.addAll(result);
  }

  // Hard line breaks, checklists and thematic breaks ("* * *") stay special lines.
  private static boolean isReflowableListItem(String line) {
    Matcher marker = LIST_ITEM_MARKER.matcher(line);
    if (!marker.find() || line.endsWith(" +")) {
      return false;
    }
    String text = line.substring(marker.end());
    return !AsciiWhitespace.isBlank(text)
        && !LIST_ITEM_MARKER.matcher(text).find()
        && !CHECKLIST_BOX.matcher(text).find();
  }

  private static void flushParagraph(List<String> buffer, Collection<String> result) {
    if (buffer.isEmpty()) {
      return;
    }
    // A template tag spanning several lines cannot be kept intact by a reflow.
    if (buffer.stream().anyMatch(TemplateTags::hasUnclosedTag)) {
      result.addAll(buffer);
      buffer.clear();
      return;
    }
    // Reflow a list item like a paragraph, then put the marker back on the first line.
    Matcher marker = LIST_ITEM_MARKER.matcher(buffer.get(0));
    boolean listItem = marker.find();
    if (listItem) {
      buffer.set(0, buffer.get(0).substring(marker.end()));
    }
    List<String> sentences = SentenceSplitter.split(collapseWhitespace(String.join(" ", buffer)));
    if (listItem) {
      sentences = keepListMarkersInline(sentences);
      result.add(marker.group() + sentences.get(0));
      result.addAll(sentences.subList(1, sentences.size()));
    } else {
      result.addAll(sentences);
    }
    buffer.clear();
  }

  // Collapses runs of whitespace to one space, except inside template tags, whose text is kept.
  private static String collapseWhitespace(String text) {
    StringBuilder collapsed = new StringBuilder(text.length());
    int start = 0;
    int i = 0;
    while (i < text.length()) {
      int afterTag = TemplateTags.skip(text, i);
      if (afterTag > i) {
        collapsed
            .append(MULTI_WHITESPACE.matcher(text.substring(start, i)).replaceAll(" "))
            .append(text, i, afterTag);
        start = afterTag;
        i = afterTag;
      } else {
        i++;
      }
    }
    collapsed.append(MULTI_WHITESPACE.matcher(text.substring(start)).replaceAll(" "));
    return collapsed.toString().trim();
  }

  // Inside a list item, a line starting with a list marker starts a new item, so keep such a
  // sentence on the line before.
  private static List<String> keepListMarkersInline(List<String> sentences) {
    List<String> merged = new ArrayList<>(sentences.size());
    for (String sentence : sentences) {
      if (!merged.isEmpty() && LIST_ITEM_MARKER.matcher(sentence).find()) {
        int last = merged.size() - 1;
        merged.set(last, merged.get(last) + " " + sentence);
      } else {
        merged.add(sentence);
      }
    }
    return merged;
  }

  static boolean isSpecialLine(String line) {
    if (line.isEmpty()) {
      return false;
    }
    char first = line.charAt(0);
    if (SPECIAL_LINE_STARTS.indexOf(first) >= 0 || isSpecialMarkup(line)) {
      return true;
    }
    if (first == '.' || first == '*' || first == '-') {
      return isBlockTitleOrListItem(line);
    }
    if (Character.isDigit(first)) {
      return ORDERED_LIST_ITEM.matcher(line).lookingAt();
    }
    return BLOCK_MACRO_OR_TERM.matcher(line).lookingAt() || isDescriptionList(line);
  }

  // Callout list items, comments, page and thematic breaks, list continuations, open blocks, hard
  // line breaks and attribute entries.
  private static boolean isSpecialMarkup(String line) {
    return CALLOUT_LIST.matcher(line).find()
        || line.startsWith("//")
        || line.startsWith("<<<")
        || "'''".equals(line)
        || "+".equals(line)
        || "--".equals(line)
        || line.endsWith(" +")
        || (line.length() > 1 && line.charAt(0) == ':' && line.charAt(1) != ':');
  }

  // A line starting with '.', '*' or '-': block title, list item or thematic break.
  private static boolean isBlockTitleOrListItem(String line) {
    if (line.length() == 1) {
      return false;
    }
    char first = line.charAt(0);
    char second = line.charAt(1);
    if (second == ' ' || (first == '.' && second != first)) {
      return true;
    }
    int i = 1;
    while (i < line.length() && line.charAt(i) == first) {
      i++;
    }
    return i == line.length() ? i >= 3 : line.charAt(i) == ' ';
  }

  private static boolean isDescriptionList(String line) {
    return (line.contains("::") || line.contains(";;")) && DESCRIPTION_LIST.matcher(line).find();
  }
}
