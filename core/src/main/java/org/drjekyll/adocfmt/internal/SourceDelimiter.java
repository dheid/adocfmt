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
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.internal.block.BlockDelimiter;
import org.drjekyll.adocfmt.internal.block.BlockTracker;
import org.drjekyll.adocfmt.internal.block.FormattingOffRegions;
import org.drjekyll.adocfmt.internal.block.VerbatimBlocks;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Ensures that {@code [source]} and {@code [listing]} attribute blocks are wrapped in {@code ----}
 * delimiters.
 *
 * <p>When a source or listing attribute line is immediately followed by code without block
 * delimiters, an opening {@code ----} is inserted before the code and a closing {@code ----} after
 * the last non-blank line. Block titles and line comments between the attribute line and the code
 * stay above the opening delimiter. Lines already inside a delimited block are left untouched.
 */
@RequiredArgsConstructor
public class SourceDelimiter implements Runnable {

  private final List<String> lines;

  // Source / listing block attribute lines: [source], [source,java], [listing],
  // [source%linenums,java], [source#id,java], etc.
  // DOTALL: U+2028, U+2029 and U+0085 are ordinary characters for Asciidoctor, not line ends.
  private static final Pattern SOURCE_BLOCK_ATTR =
      Pattern.compile("^\\[(source|listing)[,\\]%#].*", Pattern.DOTALL);

  // Block title as Asciidoctor reads it: ".Title" or "..Title", but not ". item" or "..."
  private static final Pattern BLOCK_TITLE = Pattern.compile("\\.\\.?[^ \\t.].*");

  // Line comment: "//" not followed by a third slash
  private static final Pattern COMMENT_LINE = Pattern.compile("//(?:[^/].*)?");

  /** Performs the source-delimiter insertion transformation. */
  @Override
  public void run() {
    Collection<String> result = new ArrayList<>(lines.size() + 8);
    BlockTracker bt = new BlockTracker();
    int i = 0;
    while (i < lines.size()) {
      String line = lines.get(i);

      if (bt.isOpen()) {
        result.add(line);
        bt.tryClose(line);
        i++;
        continue;
      }

      if (BlockDelimiter.isBlockDelimiter(line)) {
        result.add(line);
        bt.open(line);
        i++;
        continue;
      }

      result.add(line);
      i++;
      if (SOURCE_BLOCK_ATTR.matcher(line).matches()) {
        i = appendSourceBlock(result, i);
      }
    }
    lines.clear();
    lines.addAll(result);
  }

  /**
   * Handles the lines after a source attribute line, from {@code start} on, and returns the index
   * of the first line not appended.
   */
  private int appendSourceBlock(Collection<String> result, int start) {
    int code = start;
    while (code < lines.size() && isTitleOrComment(lines.get(code))) {
      code++;
    }
    // an existing delimiter is opened by the caller like any other
    if (code >= lines.size()
        || BlockDelimiter.isBlockDelimiter(lines.get(code))
        || isLeftAlone(lines.get(code))) {
      return start;
    }
    result.addAll(lines.subList(start, code));
    result.add("----");
    int i = code;
    while (i < lines.size() && !AsciiWhitespace.isBlank(lines.get(i))) {
      result.add(lines.get(i));
      i++;
    }
    result.add("----");
    return i;
  }

  // Block titles and line comments belong to the block metadata, which precedes the delimiter.
  // Placeholders look like line comments but stand for content.
  private static boolean isTitleOrComment(String line) {
    return BLOCK_TITLE.matcher(line).matches()
        || (COMMENT_LINE.matcher(line).matches()
            && !VerbatimBlocks.isPlaceholder(line)
            && !FormattingOffRegions.isPlaceholder(line));
  }

  // Open blocks, extracted verbatim content, regions not to be formatted and further attribute
  // lines need no delimiters.
  private static boolean isLeftAlone(String line) {
    return "--".equals(AsciiWhitespace.stripTrailing(line))
        || VerbatimBlocks.isPlaceholder(line)
        || FormattingOffRegions.isPlaceholder(line)
        || AsciiWhitespace.isBlank(line)
        || line.startsWith("[");
  }
}
