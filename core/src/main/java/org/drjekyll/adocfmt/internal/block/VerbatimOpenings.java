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

import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import org.drjekyll.adocfmt.internal.setext.SetextUnderlineDetector;

/** Recognises the lines that open a verbatim block. */
final class VerbatimOpenings {

  private static final String OPEN_BLOCK_DELIMITER = "--";
  private static final Pattern VERBATIM_DELIMITER = Pattern.compile("-{4,}|\\.{4,}|\\+{4,}|/{4,}");
  private static final Pattern QUOTE_DELIMITER = Pattern.compile("_{4,}");
  // [source], [verse, author], [literal%nowrap] and the source shorthand [,java]
  private static final Pattern VERBATIM_STYLE =
      Pattern.compile(
          "\\[(?:(?:source|listing|literal|verse|pass|stem|latexmath|asciimath|comment)[,\\]%#.]|,).*");

  private static final Pattern BLOCK_METADATA = Pattern.compile("\\[.*]|\\.[^. ].*");

  private VerbatimOpenings() {}

  static boolean opens(List<String> lines, int index, Collection<String> enclosing) {
    String line = lines.get(index).stripTrailing();
    if (line.startsWith(VerbatimBlocks.FENCE)) {
      return true;
    }
    if (VERBATIM_DELIMITER.matcher(line).matches()) {
      return !enclosing.isEmpty() || !isSetextUnderline(lines, index);
    }
    boolean styleable =
        OPEN_BLOCK_DELIMITER.equals(line) || QUOTE_DELIMITER.matcher(line).matches();
    return styleable && !enclosing.contains(line) && hasVerbatimStyle(lines, index);
  }

  // Setext headings cannot occur inside blocks, so callers only ask outside of them
  static boolean isSetextUnderline(List<String> lines, int index) {
    if (index == 0) {
      return false;
    }
    String previous = lines.get(index - 1).stripTrailing();
    return !BlockDelimiter.isBlockDelimiter(previous)
        && SetextUnderlineDetector.detectSetextUnderline(previous, lines.get(index).stripTrailing())
            != null;
  }

  private static boolean hasVerbatimStyle(List<String> lines, int index) {
    for (int i = index - 1; i >= 0; i--) {
      String line = lines.get(i).stripTrailing();
      if (!BLOCK_METADATA.matcher(line).matches()) {
        return false;
      }
      if (VERBATIM_STYLE.matcher(line).matches()) {
        return true;
      }
    }
    return false;
  }
}
