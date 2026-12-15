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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.stream.Stream;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Guards documents with Unicode whitespace. {@code unicodeSpaces} leaves out the positions and the
 * options at which these characters are still lost.
 */
class UnicodeWhitespaceTest {

  private static Asciidoctor asciidoctor;

  @BeforeAll
  static void startAsciidoctor() {
    asciidoctor = Asciidoctor.Factory.create();
  }

  @AfterAll
  static void stopAsciidoctor() {
    asciidoctor.close();
  }

  static Stream<Arguments> fixtures() {
    // title case is left out, because it changes the rendered text by design
    AsciidocFormatterConfig allOptions = allOptionsBuilder().build();
    AsciidocFormatterConfig keepingSpaces =
        allOptionsBuilder().oneSentencePerLine(false).removeTrailingWhitespace(false).build();
    return Stream.of(
        Arguments.of("nonBreakingSpaces", allOptions),
        Arguments.of("unicodeSpaces", keepingSpaces),
        Arguments.of("tabs", allOptions),
        Arguments.of("byteOrderMark", allOptions));
  }

  private static AsciidocFormatterConfig.AsciidocFormatterConfigBuilder allOptionsBuilder() {
    return AsciidocFormatterConfig.builder()
        .normalizeSetextHeadings(true)
        .collapseConsecutiveBlankLines(true)
        .oneSentencePerLine(true)
        .normalizeBlockDelimiters(true)
        .removeTrailingHeaderEqualsSign(true)
        .removeTrailingWhitespace(true)
        .normalizeListBullets(true)
        .normalizeOrderedListMarkers(true)
        .ensureHeadingBlankLines(true)
        .ensureSourceDelimiters(true);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("fixtures")
  void formatsAsExpected(String fixture, AsciidocFormatterConfig config)
      throws IOException, UnsupportedLineEndingException {
    String output = new AsciidocFormatter(config).format(read(fixture + "Before"));

    assertThat(output).isEqualTo(read(fixture + "After"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("fixtures")
  void isIdempotent(String fixture, AsciidocFormatterConfig config)
      throws IOException, UnsupportedLineEndingException {
    AsciidocFormatter formatter = new AsciidocFormatter(config);
    String output = formatter.format(read(fixture + "Before"));

    assertThat(formatter.format(output)).isEqualTo(output);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("fixtures")
  void endsWithExactlyOneNewline(String fixture, AsciidocFormatterConfig config)
      throws IOException, UnsupportedLineEndingException {
    String output = new AsciidocFormatter(config).format(read(fixture + "Before"));

    assertThat(output).endsWith("\n").doesNotEndWith("\n\n");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("fixtures")
  void preservesSemantics(String fixture, AsciidocFormatterConfig config)
      throws IOException, UnsupportedLineEndingException {
    String input = read(fixture + "Before");
    String output = new AsciidocFormatter(config).format(input);

    assertThat(render(output)).isEqualTo(render(input));
  }

  private static String render(String source) {
    Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
    // only ASCII whitespace is collapsed, so a lost Unicode space still shows
    return asciidoctor.convert(source, options).replaceAll("\\s+", " ").trim();
  }

  private static String read(String name) throws IOException {
    String path = "fixtures/unicode-whitespace/" + name + ".adoc";
    try (InputStream stream = ClassLoader.getSystemResourceAsStream(path)) {
      return new String(
          Objects.requireNonNull(stream, path).readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
