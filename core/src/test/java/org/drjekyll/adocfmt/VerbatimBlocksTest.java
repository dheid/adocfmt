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
package org.drjekyll.adocfmt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.drjekyll.adocfmt.internal.block.VerbatimBlocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VerbatimBlocksTest {

  private static final AsciidocFormatter ALL_OPTIONS =
      new AsciidocFormatter(
          AsciidocFormatterConfig.builder()
              .normalizeSetextHeadings(true)
              .collapseConsecutiveBlankLines(true)
              .oneSentencePerLine(true)
              .normalizeBlockDelimiters(true)
              .removeTrailingHeaderEqualsSign(true)
              .titleCase(true)
              .removeTrailingWhitespace(true)
              .normalizeListBullets(true)
              .normalizeOrderedListMarkers(true)
              .ensureHeadingBlankLines(true)
              .ensureSourceDelimiters(true)
              .build());

  @ParameterizedTest
  @ValueSource(
      strings = {
        "listing",
        "literal",
        "passthrough",
        "comment",
        "fence",
        "sourceOpenBlock",
        "shorthandOpenBlock",
        "verseBlock",
        "nestedInExample",
        "asciidocTableCell",
        "literalTableCell",
        "nestedDelimiterLines",
        "unclosed",
        "emptyBlock",
        "sourceBeforeLongDelimiters",
        "unclosedNestedDelimiter",
        "nestedInCompounds",
        "lineSeparatorMetadata"
      })
  void keepsVerbatimContent(String name) throws IOException, UnsupportedLineEndingException {
    String input = readFixture(name);

    assertThat(ALL_OPTIONS.format(input)).isEqualTo(input);
  }

  @ParameterizedTest
  @ValueSource(strings = {"\n", "\r\n"})
  void formatsContentOfCompoundBlocks(String lineEnding)
      throws IOException, UnsupportedLineEndingException {
    String input = readFixture("compoundBefore").replace("\n", lineEnding);
    String expected = readFixture("compoundAfter").replace("\n", lineEnding);

    assertThat(ALL_OPTIONS.format(input)).isEqualTo(expected);
  }

  @Test
  void endsUnclosedVerbatimBlockWithItsEnclosingBlock()
      throws IOException, UnsupportedLineEndingException {
    String input = readFixture("unclosedInExampleBefore");

    assertThat(ALL_OPTIONS.format(input)).isEqualTo(readFixture("unclosedInExampleAfter"));
  }

  @Test
  void refusesToRestoreWhenAPlaceholderGotLost() {
    List<String> lines = new ArrayList<>(List.of("----", "code", "----"));
    VerbatimBlocks verbatimBlocks = VerbatimBlocks.extract(lines);
    lines.clear();

    assertThatIllegalStateException().isThrownBy(() -> verbatimBlocks.restore(lines));
  }

  private static String readFixture(String name) throws IOException {
    try (InputStream stream =
        VerbatimBlocksTest.class.getResourceAsStream("/fixtures/verbatim/" + name + ".adoc")) {
      return new String(Objects.requireNonNull(stream).readAllBytes(), StandardCharsets.UTF_8)
          .replace("\r\n", "\n");
    }
  }
}
