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

import static org.assertj.core.api.Assertions.assertThat;

import org.drjekyll.adocfmt.AsciidocFormatterTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OrderedListMarkerNormalizerTest {

  private static String apply(String input) {
    return AsciidocFormatterTestSupport.apply(input, cfg -> cfg.normalizeOrderedListMarkers(true));
  }

  @Test
  void numberedListItemConvertedToAsciidocStyle() {
    assertThat(apply("1. First item")).isEqualTo(". First item\n");
  }

  @Test
  void largeNumberConvertedToAsciidocStyle() {
    assertThat(apply("42. Some item")).isEqualTo(". Some item\n");
  }

  @Test
  void multipleNumberedItemsAllConverted() {
    assertThat(apply("1. First\n2. Second\n3. Third")).isEqualTo(". First\n. Second\n. Third\n");
  }

  @Test
  void asciidocDotStyleUnchanged() {
    String input = ". First\n. Second\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void numberedListInsideCodeBlockUntouched() {
    String input = "----\n1. not a list item\n----\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void decimalNumberNotConvertedToListMarker() {
    String input = "Version 3.14 is released.\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void orderedListNormalizationIsIdempotent() {
    String input = "1. First\n2. Second\n3. Third";
    String once = apply(input);
    String twice = apply(once);
    assertThat(twice).isEqualTo(once);
  }

  @Test
  void numberedListWithTabAfterNumberConverted() {
    assertThat(apply("1.\tFirst item")).isEqualTo(". First item\n");
  }

  @Test
  void digitsWithNoFollowingCharUnchanged() {
    // While loop exits because i reaches end of string (not because of non-digit)
    assertThat(apply("123")).isEqualTo("123\n");
  }

  @Test
  void digitDotAtEndOfLineUnchanged() {
    // i+1 >= line.length() — nothing follows the dot
    assertThat(apply("1.")).isEqualTo("1.\n");
  }

  @Test
  void digitFollowedByNonDotUnchanged() {
    // charAt(i) != '.' — the char after digits is not a dot
    assertThat(apply("1x item")).isEqualTo("1x item\n");
  }

  @Test
  void digitDotNonSeparatorUnchanged() {
    // sep is neither space nor tab
    assertThat(apply("1.x item")).isEqualTo("1.x item\n");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "a\n2. b\n",
        "a\n1. b\n",
        "1.a\n2. b\n",
        "1.　a\n2. b\n",
        "١. a\n2. b\n",
        "NOTE: a\n2. b\n",
        "  literal\n2. b\n",
        "a\n== b\n2. c\n",
        "a\n// comment\n2. b\n",
        "* a\n+\nb\n1. c\n",
        "a\n\n+\n2. b\n",
        ". a\n\n  literal\n2. b\n"
      })
  void numberedLineContinuingParagraphUnchanged(String input) {
    assertThat(apply(input)).isEqualTo(input);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          a\\n\\n1. b                   | a\\n\\n. b\\n
          == S\\n1. a                   | == S\\n. a\\n
          .Title\\n1. a                 | .Title\\n. a\\n
          [arabic]\\n1. a               | [arabic]\\n. a\\n
          1. a\\nwrapped\\n2. b         | . a\\nwrapped\\n. b\\n
          * a\\nwrapped\\n2. b          | * a\\nwrapped\\n. b\\n
          - a\\n2. b                    | - a\\n. b\\n
          . a\\n2. b                    | . a\\n. b\\n
          <1> a\\n2. b                  | <1> a\\n. b\\n
          term::\\n2. b                 | term::\\n. b\\n
          term:: text\\n2. b            | term:: text\\n. b\\n
          ----\\ncode\\n----\\n1. a     | ----\\ncode\\n----\\n. a\\n
          --\\n1. a\\n--                | --\\n. a\\n--\\n
          a\\n\\nifdef::x[]\\n1. b      | a\\n\\nifdef::x[]\\n. b\\n
          image::a.png[]\\n1. b         | image::a.png[]\\n. b\\n
          1. a\\n+\\nb\\n2. c            | . a\\n+\\nb\\n. c\\n
          1. a\\n\\n+\\n2. c             | . a\\n\\n+\\n. c\\n
          == S::\\nb\\n2. c              | == S::\\nb\\n2. c\\n
          """)
  void numberedListItemOutsideParagraphConverted(String input, String expected) {
    assertThat(apply(input.translateEscapes())).isEqualTo(expected.translateEscapes());
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void numberedItemAfterHeadingWithLineSeparatorConverted(int codePoint) {
    String separator = Character.toString(codePoint);
    String heading = "== Heading" + separator + "with separator\n";

    assertThat(apply(heading + "1. item")).isEqualTo(heading + ". item\n");
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void numberedItemAfterBlockTitleWithLineSeparatorConverted(int codePoint) {
    String title = ".Title" + Character.toString(codePoint) + "more\n";

    assertThat(apply(title + "1. item")).isEqualTo(title + ". item\n");
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void numberedItemAfterDirectiveWithLineSeparatorConverted(int codePoint) {
    String operand = "\"a" + Character.toString(codePoint) + "b\"";
    String directive = "ifeval::[" + operand + " == " + operand + "]\n";

    assertThat(apply(directive + "1. item")).isEqualTo(directive + ". item\n");
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void numberedItemAfterBlockMacroWithLineSeparatorConverted(int codePoint) {
    String image = "image::a.png[Alt" + Character.toString(codePoint) + "text]\n";

    assertThat(apply(image + "1. item")).isEqualTo(image + ". item\n");
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void numberedItemWithLineSeparatorConverted(int codePoint) {
    String separator = Character.toString(codePoint);

    assertThat(apply("1. one" + separator + "more\n2. two"))
        .isEqualTo(". one" + separator + "more\n. two\n");
  }
}
