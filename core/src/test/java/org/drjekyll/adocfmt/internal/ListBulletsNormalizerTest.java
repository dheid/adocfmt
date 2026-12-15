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
import org.drjekyll.adocfmt.ListBullet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ListBulletsNormalizerTest {

  private static String apply(String input) {
    return AsciidocFormatterTestSupport.apply(input, cfg -> cfg.normalizeListBullets(true));
  }

  private static String applyHyphen(String input) {
    return AsciidocFormatterTestSupport.apply(
        input, cfg -> cfg.normalizeListBullets(true).listBullet(ListBullet.HYPHEN));
  }

  @Test
  void dashListItemConvertedToAsterisk() {
    assertThat(apply("- first item")).isEqualTo("* first item\n");
  }

  @Test
  void multipleDashItemsAllConverted() {
    assertThat(apply("- one\n- two\n- three")).isEqualTo("* one\n* two\n* three\n");
  }

  @Test
  void asteriskListItemUnchanged() {
    String input = "* existing asterisk item\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void nestedAsteriskItemsUnchanged() {
    String input = "* level one\n** level two\n*** level three\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void mixedItemsUnchanged() {
    String input =
"""
- characters can be escaped using a {backslash}
* for instance, you can escape a quote inside emphasized text like _Here\\'s Johnny!_
- you can safely use reserved XML characters like <, > and &, which are escaped when converting
- force a space{sp}between inline elements using the \\{sp} attribute
""";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void hyphenAfterNestedAsteriskItemKeptAsDeeperLevel() {
    String input = "* a\n** b\n- c\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void listContinuedAfterBlankLineWithAsteriskKeepsHyphen() {
    String input = "- a\n\n* b\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void indentedTargetBulletKeepsListBullets() {
    String input = "- a\n  * b\n- c\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void continuationAfterBlankLineKeepsList() {
    String input = "- a\n\n+\ntext\n\n* b\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void blockAttachedWithAttributeLineKeepsList() {
    String input = "- a\n+\n[source]\n----\nx\n----\n* b\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void dashInsideCodeBlockUntouched() {
    String input = "----\n- not a list item\n----\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void blockDelimiterDashesNotConvertedToAsterisk() {
    String input = "----\ncode\n----\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void dashLineContinuingParagraphUnchanged() {
    String input =
        "Lorem ipsum dolor sit amet\n- consectetur adipiscing elit, sed do eiusmod tempor.\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void dashListAfterBlankLineConverted() {
    assertThat(apply("Paragraph\n\n- one\n- two")).isEqualTo("Paragraph\n\n* one\n* two\n");
  }

  @Test
  void dashListAfterBlockAttributeAndTitleConverted() {
    assertThat(apply("Paragraph\n\n[square]\n.Title\n- one"))
        .isEqualTo("Paragraph\n\n[square]\n.Title\n* one\n");
  }

  @Test
  void dashListDirectlyAfterHeadingConverted() {
    assertThat(apply("== Section\n- one")).isEqualTo("== Section\n* one\n");
  }

  @Test
  void dashItemAfterWrappedItemTextConverted() {
    assertThat(apply("- one\nwrapped text\n- two")).isEqualTo("* one\nwrapped text\n* two\n");
  }

  @Test
  void listBulletsNormalizationIsIdempotent() {
    String input = "- one\n- two";
    String once = apply(input);
    String twice = apply(once);
    assertThat(twice).isEqualTo(once);
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void dashItemAfterHeadingWithLineSeparatorConverted(int codePoint) {
    String separator = Character.toString(codePoint);
    String heading = "== Heading" + separator + "with separator\n";

    assertThat(apply(heading + "- item")).isEqualTo(heading + "* item\n");
  }

  @ParameterizedTest
  @ValueSource(ints = {0x2028, 0x2029, 0x0085})
  void dashItemAfterBlockTitleWithLineSeparatorConverted(int codePoint) {
    String title = ".Title" + Character.toString(codePoint) + "more\n";

    assertThat(apply(title + "- item")).isEqualTo(title + "* item\n");
  }

  @Test
  void asteriskItemsConvertedToHyphen() {
    assertThat(applyHyphen("* one\n* two")).isEqualTo("- one\n- two\n");
  }

  @Test
  void nestedAsteriskLevelsKeptWhenConvertingToHyphen() {
    assertThat(applyHyphen("* one\n** nested\n* two")).isEqualTo("- one\n** nested\n- two\n");
  }

  @Test
  void listWithHyphenKeepsAsteriskItems() {
    String input = "* one\n- nested by the other bullet\n* two\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void asteriskAfterNestedItemKeptAsDeeperLevelWhenConvertingToHyphen() {
    String input = "- a\n** b\n* c\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void listContinuedAfterBlankLineWithHyphenKeepsAsterisk() {
    String input = "* a\n\n- b\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void hyphenItemsUnchangedWhenConvertingToHyphen() {
    String input = "- one\n- two\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void asteriskLineContinuingParagraphUnchanged() {
    String input = "Lorem ipsum dolor sit amet\n* consectetur adipiscing elit.\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void asteriskInsideCodeBlockUntouchedWhenConvertingToHyphen() {
    String input = "----\n* not a list item\n----\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void asteriskThematicBreakNotConvertedToHyphen() {
    String input = "* * *\n";
    assertThat(applyHyphen(input)).isEqualTo(input);
  }

  @Test
  void hyphenThematicBreakNotConvertedToAsterisk() {
    String input = "- - -\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void listWithHyphenThematicBreakKeepsItsBullets() {
    String input = "- one\n- - -\n";
    assertThat(apply(input)).isEqualTo(input);
  }

  @Test
  void hyphenItemWithMoreThanThreeHyphensConverted() {
    assertThat(apply("- - - -")).isEqualTo("* - - -\n");
  }

  @Test
  void hyphenNormalizationIsIdempotent() {
    String once = applyHyphen("* one\n** nested\n* two");
    assertThat(applyHyphen(once)).isEqualTo(once);
  }
}
