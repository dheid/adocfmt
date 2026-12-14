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

/**
 * Finds the tags of template preprocessors such as Liquid ({@code {% … %}}, {@code {{ … }}}) and
 * Hugo ({@code {{< … >}}}, {@code {{% … %}}}) in a text, so that a reflow never breaks one.
 *
 * <p>A tag starts with {@code {%} and ends at the next {@code %}}, or starts with {@code {{} and
 * ends at the next {@code }}}. A single brace, as in the attribute reference {@code {name}}, does
 * not start a tag.
 */
final class TemplateTags {

  private static final String LIQUID_TAG_OPENER = "{%";
  private static final String LIQUID_TAG_CLOSER = "%}";
  private static final String EXPRESSION_OPENER = "{{";
  private static final String EXPRESSION_CLOSER = "}}";
  private static final int DELIMITER_LENGTH = 2;
  private static final int NO_TAG = -1;

  private TemplateTags() {}

  /**
   * Returns the index after the tag that starts at {@code from}, or {@code from} if no complete tag
   * starts there.
   */
  static int skip(String text, int from) {
    int end = tagEnd(text, from);
    return end == NO_TAG ? from : end;
  }

  /** Tells whether the line opens a tag that it does not close. */
  static boolean hasUnclosedTag(String line) {
    int i = 0;
    while (i < line.length()) {
      if (opensTag(line, i)) {
        int end = tagEnd(line, i);
        if (end == NO_TAG) {
          return true;
        }
        i = end;
      } else {
        i++;
      }
    }
    return false;
  }

  private static boolean opensTag(String text, int from) {
    return text.startsWith(LIQUID_TAG_OPENER, from) || text.startsWith(EXPRESSION_OPENER, from);
  }

  private static int tagEnd(String text, int from) {
    String closer;
    if (text.startsWith(LIQUID_TAG_OPENER, from)) {
      closer = LIQUID_TAG_CLOSER;
    } else if (text.startsWith(EXPRESSION_OPENER, from)) {
      closer = EXPRESSION_CLOSER;
    } else {
      return NO_TAG;
    }
    int closerStart = text.indexOf(closer, from + DELIMITER_LENGTH);
    return closerStart < 0 ? NO_TAG : closerStart + DELIMITER_LENGTH;
  }
}
