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
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.drjekyll.adocfmt.internal.block.FormattingOffRegions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FormattingOffRegionsTest {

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
              .tableBlankLines(TableBlankLines.ALL)
              .tableLayout(TableLayout.AUTO)
              .build());

  @ParameterizedTest
  @ValueSource(strings = {"region", "unclosed", "inVerbatimBlocks", "lookAlikes"})
  void formatsOnlyOutsideOfRegions(String name) throws IOException, UnsupportedLineEndingException {
    String input = readFixture(name + "Before");

    assertThat(ALL_OPTIONS.format(input)).isEqualTo(readFixture(name + "After"));
  }

  @Test
  void keepsRegionWithWindowsLineEndings() throws IOException, UnsupportedLineEndingException {
    String input = readFixture("regionBefore").replace("\n", "\r\n");

    assertThat(ALL_OPTIONS.format(input))
        .isEqualTo(readFixture("regionAfter").replace("\n", "\r\n"));
  }

  @Test
  void leavesSourceAttributeLineBeforeRegionAlone()
      throws IOException, UnsupportedLineEndingException {
    String input = readFixture("sourceBeforeRegion");

    assertThat(ALL_OPTIONS.format(input)).isEqualTo(input);
  }

  @Test
  void endsUnclosedRegionAtTheEndOfTheDocumentWithANewline() throws UnsupportedLineEndingException {
    assertThat(ALL_OPTIONS.format("// adocfmt-off\nKeep.   As is.   "))
        .isEqualTo("// adocfmt-off\nKeep.   As is.   \n");
  }

  @Test
  void keepsMarkersInFrontMatter() throws UnsupportedLineEndingException {
    String input = "---\n// adocfmt-off\n---\nFirst.   Second.\n";

    assertThat(ALL_OPTIONS.format(input)).isEqualTo("---\n// adocfmt-off\n---\nFirst.\nSecond.\n");
  }

  @ParameterizedTest
  @ValueSource(strings = {"region", "unclosed", "inVerbatimBlocks", "lookAlikes"})
  void isIdempotent(String name) throws IOException, UnsupportedLineEndingException {
    String output = ALL_OPTIONS.format(readFixture(name + "Before"));

    assertThat(ALL_OPTIONS.format(output)).isEqualTo(output);
  }

  @ParameterizedTest
  @ValueSource(strings = {"region", "unclosed", "inVerbatimBlocks", "lookAlikes"})
  void preservesSemantics(String name) throws IOException, UnsupportedLineEndingException {
    // title case changes the text of headings on purpose, so it is left out here
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder()
                .normalizeSetextHeadings(true)
                .collapseConsecutiveBlankLines(true)
                .oneSentencePerLine(true)
                .normalizeBlockDelimiters(true)
                .removeTrailingHeaderEqualsSign(true)
                .removeTrailingWhitespace(true)
                .normalizeListBullets(true)
                .normalizeOrderedListMarkers(true)
                .ensureHeadingBlankLines(true)
                .ensureSourceDelimiters(true)
                .build());
    String input = readFixture(name + "Before");
    String output = formatter.format(input);

    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @Test
  void refusesToRestoreWhenAPlaceholderGotLost() {
    List<String> lines = new ArrayList<>(List.of("// adocfmt-off", "text", "// adocfmt-on"));
    FormattingOffRegions regions = FormattingOffRegions.extract(lines);
    lines.clear();

    assertThatIllegalStateException().isThrownBy(() -> regions.restore(lines));
  }

  private static String normalizeHtml(String html) {
    return html.replaceAll("\\s+", " ").trim();
  }

  private static String readFixture(String name) throws IOException {
    try (InputStream stream =
        FormattingOffRegionsTest.class.getResourceAsStream("/fixtures/ignore/" + name + ".adoc")) {
      return new String(Objects.requireNonNull(stream).readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
