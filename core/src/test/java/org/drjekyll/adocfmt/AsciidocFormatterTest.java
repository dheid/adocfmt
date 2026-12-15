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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.List;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AsciidocFormatterTest {

  private static final AsciidocFormatterConfig ALL_OPTIONS =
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
          .build();

  private static final AsciidocFormatterConfig SOURCE_DELIMITERS =
      AsciidocFormatterConfig.builder().ensureSourceDelimiters(true).build();

  // -------------------------------------------------------------------------
  // format(String)
  // -------------------------------------------------------------------------

  @Test
  void formatStringIsIdempotent() throws UnsupportedLineEndingException {
    String input = "= My Document Title\n\nFirst sentence. Second sentence here.\n";
    AsciidocFormatter formatter = new AsciidocFormatter(ALL_OPTIONS);
    String firstPass = formatter.format(input);
    assertThat(formatter.format(firstPass)).as("formatter must be idempotent").isEqualTo(firstPass);
  }

  @Test
  void formatStringProtectsDelimitedRegions() throws UnsupportedLineEndingException {
    String input =
        """
        ----
        listing block
        ----

        ....
        literal block
        ....

        ++++
        passthrough block
        ++++

        ////
        comment block
        ////

        [source,java]
        ----
        public void foo() {}
        ----
        """;
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .as("protected regions must not be altered")
        .isEqualTo(input);
  }

  @Test
  void keepsCommentsInTables() throws UnsupportedLineEndingException {
    String input =
        """
        |===
        |Datum| Version |  Autor(en)kennung | Erl\u00e4uterung
        // some comment
        |21.03.2026 | 1.0 | YI01623 |  Erstellung
        // another comment
        |===
        """;
    String expected =
        """
        |===
        | Datum      | Version | Autor(en)kennung | Erl\u00e4uterung
        // some comment
        | 21.03.2026 | 1.0     | YI01623          | Erstellung
        // another comment
        |===
        """;
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .as("protected regions must not be altered")
        .isEqualTo(expected);
  }

  @Test
  void formatStringPreservesSemantics() throws UnsupportedLineEndingException {
    String input =
        "my document title\n=================\n\nFirst sentence. Second sentence here.\n";
    String output = new AsciidocFormatter(ALL_OPTIONS).format(input);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .as("formatted HTML must be semantically equivalent")
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @Test
  void oneSentencePerLineInListItems() throws Exception {
    AsciidocFormatterConfig config =
        AsciidocFormatterConfig.builder().oneSentencePerLine(true).build();
    testResource(
        "fixtures/lists/listItemSentencesBefore.adoc",
        "fixtures/lists/listItemSentencesAfter.adoc",
        config);
  }

  @Test
  void oneSentencePerLineInListItemsPreservesSemantics() throws Exception {
    String input = readResource("fixtures/lists/listItemSentencesBefore.adoc");
    AsciidocFormatter formatter =
        new AsciidocFormatter(AsciidocFormatterConfig.builder().oneSentencePerLine(true).build());
    String output = formatter.format(input);
    assertThat(formatter.format(output)).as("idempotent").isEqualTo(output);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @ParameterizedTest
  @CsvSource({
    "listBullets, ASTERISK, Asterisk",
    "listBullets, HYPHEN, Hyphen",
    "listNesting, ASTERISK, Asterisk",
    "listNesting, HYPHEN, Hyphen"
  })
  void normalizesListBulletsToConfiguredBullet(
      String fixture, ListBullet bullet, String expectedSuffix) throws Exception {
    testResource(
        "fixtures/lists/" + fixture + "Before.adoc",
        "fixtures/lists/" + fixture + expectedSuffix + "After.adoc",
        listBulletsConfig(bullet));
  }

  @ParameterizedTest
  @CsvSource({
    "listBullets, ASTERISK",
    "listBullets, HYPHEN",
    "listNesting, ASTERISK",
    "listNesting, HYPHEN"
  })
  void listBulletNormalizationPreservesSemantics(String fixture, ListBullet bullet)
      throws Exception {
    String input = readResource("fixtures/lists/" + fixture + "Before.adoc");
    String output = new AsciidocFormatter(listBulletsConfig(bullet)).format(input);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @ParameterizedTest
  @CsvSource({
    "listBullets, ASTERISK",
    "listBullets, HYPHEN",
    "listNesting, ASTERISK",
    "listNesting, HYPHEN"
  })
  void listBulletNormalizationIsIdempotent(String fixture, ListBullet bullet) throws Exception {
    AsciidocFormatter formatter = new AsciidocFormatter(listBulletsConfig(bullet));
    String output = formatter.format(readResource("fixtures/lists/" + fixture + "Before.adoc"));
    assertThat(formatter.format(output)).isEqualTo(output);
  }

  @Test
  void oneSentencePerLineKeepsTemplateTagsIntact() throws Exception {
    AsciidocFormatterConfig config =
        AsciidocFormatterConfig.builder().oneSentencePerLine(true).build();
    testResource(
        "fixtures/templates/templateTagsBefore.adoc",
        "fixtures/templates/templateTagsAfter.adoc",
        config);
  }

  @Test
  void oneSentencePerLineWithTemplateTagsPreservesSemantics() throws Exception {
    String input = readResource("fixtures/templates/templateTagsBefore.adoc");
    AsciidocFormatter formatter =
        new AsciidocFormatter(AsciidocFormatterConfig.builder().oneSentencePerLine(true).build());
    String output = formatter.format(input);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @Test
  void oneSentencePerLineWithTemplateTagsIsIdempotent() throws Exception {
    String input = readResource("fixtures/templates/templateTagsBefore.adoc");
    AsciidocFormatter formatter =
        new AsciidocFormatter(AsciidocFormatterConfig.builder().oneSentencePerLine(true).build());
    String output = formatter.format(input);
    assertThat(formatter.format(output)).isEqualTo(output);
  }

  @Test
  void keepsFrontMatter() throws Exception {
    testResource(
        "fixtures/frontmatter/frontMatterBefore.adoc",
        "fixtures/frontmatter/frontMatterAfter.adoc",
        ALL_OPTIONS);
  }

  @Test
  void keepsFrontMatterWithDefaultOptions() throws Exception {
    String input = readResource("fixtures/frontmatter/frontMatterBefore.adoc");
    String frontMatter = input.substring(0, input.indexOf("= Doc"));
    assertThat(new AsciidocFormatter(AsciidocFormatterConfig.builder().build()).format(input))
        .startsWith(frontMatter + "= Doc\n");
  }

  @Test
  void frontMatterIsIdempotentAndPreservesSemantics() throws Exception {
    String input = readResource("fixtures/frontmatter/frontMatterBefore.adoc");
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
    String output = formatter.format(input);
    assertThat(output).startsWith(input.substring(0, input.indexOf("= Doc")));
    assertThat(formatter.format(output)).as("idempotent").isEqualTo(output);
    assertThat(output).as("trailing newline").endsWith("\n").doesNotEndWith("\n\n");
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      Options skipFrontMatter =
          Options.builder()
              .safe(SafeMode.SAFE)
              .standalone(false)
              .attributes(Attributes.builder().attribute("skip-front-matter").build())
              .build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
      assertThat(normalizeHtml(asciidoctor.convert(output, skipFrontMatter)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, skipFrontMatter)));
    }
  }

  @Test
  void keepsTrailingWhitespaceInFrontMatter() throws UnsupportedLineEndingException {
    String input = "---\ntitle: Foo.  \n---\nText.  \n";
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .isEqualTo("---\ntitle: Foo.  \n---\nText.\n");
  }

  @Test
  void keepsFrontMatterWithoutDocument() throws UnsupportedLineEndingException {
    String input = "---\ntitle: Foo. Bar baz.\n---\n";
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input)).isEqualTo(input);
  }

  @Test
  void keepsFrontMatterWithCrlfLineEndings() throws UnsupportedLineEndingException {
    String input = "---\r\ntitle: Foo. Bar baz.\r\n---\r\nOne. Two.\r\n";
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .isEqualTo("---\r\ntitle: Foo. Bar baz.\r\n---\r\nOne.\r\nTwo.\r\n");
  }

  @Test
  void formatsUnclosedFrontMatterAsDocument() throws UnsupportedLineEndingException {
    String input = "---\ntitle: Foo. Bar baz.\n";
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .isEqualTo("---\ntitle: Foo.\nBar baz.\n");
  }

  @Test
  void formatsDashesThatDoNotStartTheDocument() throws UnsupportedLineEndingException {
    String input = "Intro.\n\n---\ntitle: Foo. Bar baz.\n---\n";
    assertThat(new AsciidocFormatter(ALL_OPTIONS).format(input))
        .isEqualTo("Intro.\n\n---\ntitle: Foo.\nBar baz.\n---\n");
  }

  @Test
  void formatStringPreservesCalloutSemantics() throws UnsupportedLineEndingException {
    String input =
        """
        [source,ruby]
        ----
        require 'sinatra' <1>
        get '/hi' do <2>
        ----
        <1> Library import
        <2> URL mapping
        """;
    String output = new AsciidocFormatter(ALL_OPTIONS).format(input);
    assertThat(output).isEqualTo(input);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @Test
  void formatStringPreservesCrlfLineEndings() throws UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().collapseConsecutiveBlankLines(true).build());
    assertThat(formatter.format("line1\r\n\r\n\r\nline2")).isEqualTo("line1\r\n\r\nline2\r\n");
  }

  @Test
  void formatStringPreservesCrLineEndings() throws UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().collapseConsecutiveBlankLines(true).build());
    assertThat(formatter.format("line1\r\r\rline2")).isEqualTo("line1\r\rline2\r");
  }

  @Test
  void formatStringWithNoLineEndingsFormatsText() throws UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    assertThat(formatter.format("== Title ==")).isEqualTo("== Title" + System.lineSeparator());
  }

  @Test
  void formatStringWithMixedLineEndingsThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format("line1\nline2\r\nline3"))
        .isInstanceOf(UnsupportedLineEndingException.class);
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatStringNullThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format((String) null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void someOptionsEnabled() throws Exception {
    testResource(
        "fixtures/options/customOptionsBefore.adoc",
        "fixtures/options/customOptionsAfter.adoc",
        AsciidocFormatterConfig.builder()
            .normalizeSetextHeadings(true)
            .oneSentencePerLine(true)
            .normalizeBlockDelimiters(true)
            .removeTrailingHeaderEqualsSign(true)
            .build());
  }

  @Test
  void sourceDelimitersFollowBlockMetadata() throws Exception {
    testResource(
        "fixtures/source/blockMetadataBefore.adoc",
        "fixtures/source/blockMetadataAfter.adoc",
        SOURCE_DELIMITERS);
  }

  @Test
  void sourceDelimitersAfterBlockMetadataAreIdempotent() throws Exception {
    AsciidocFormatter formatter = new AsciidocFormatter(SOURCE_DELIMITERS);
    String output = formatter.format(readResource("fixtures/source/blockMetadataBefore.adoc"));

    assertThat(formatter.format(output)).isEqualTo(output);
  }

  @Test
  void sourceDelimitersAfterBlockMetadataPreserveSemantics() throws Exception {
    String input = readResource("fixtures/source/blockMetadataBefore.adoc");
    String output = new AsciidocFormatter(SOURCE_DELIMITERS).format(input);
    try (Asciidoctor asciidoctor = Asciidoctor.Factory.create()) {
      Options options = Options.builder().safe(SafeMode.SAFE).standalone(false).build();
      assertThat(normalizeHtml(asciidoctor.convert(output, options)))
          .isEqualTo(normalizeHtml(asciidoctor.convert(input, options)));
    }
  }

  @Test
  void allOptionsEnabled() throws Exception {
    testResource(
        "fixtures/options/allOptionsBefore.adoc",
        "fixtures/options/allOptionsAfter.adoc",
        ALL_OPTIONS);
  }

  @Test
  void longTableFormatting() throws Exception {
    testResource(
        "fixtures/table/longTableBefore.adoc", "fixtures/table/longTableAfter.adoc", ALL_OPTIONS);
  }

  @Test
  void blankLinesFormatting() throws Exception {
    testResource(
        "fixtures/table/blankLinesBefore.adoc",
        "fixtures/table/blankLinesAfter.adoc",
        AsciidocFormatterConfig.builder().build());
  }

  @Test
  void keepsIncludes() throws Exception {
    testResource(
        "fixtures/table/includesInTables.adoc",
        "fixtures/table/includesInTables.adoc",
        ALL_OPTIONS);
  }

  @Test
  void keepsCellContinuationLines() throws Exception {
    testResource(
        "fixtures/table/continuationLines.adoc",
        "fixtures/table/continuationLines.adoc",
        ALL_OPTIONS);
  }

  @Test
  void keepsCellContinuationLinesThatStartNewCell() throws Exception {
    testResource(
        "fixtures/table/continuationLineWithCell.adoc",
        "fixtures/table/continuationLineWithCell.adoc",
        ALL_OPTIONS);
  }

  @Test
  void keepsCellStyleOperatorsInTables() throws Exception {
    testResource(
        "fixtures/table/cellStyleOperators.adoc",
        "fixtures/table/cellStyleOperators.adoc",
        ALL_OPTIONS);
  }

  @Test
  void keepsPreprocessorDirectivesInTables() throws Exception {
    testResource(
        "fixtures/table/preprocessorDirectives.adoc",
        "fixtures/table/preprocessorDirectives.adoc",
        ALL_OPTIONS);
  }

  // -------------------------------------------------------------------------
  // format(CharSequence)
  // -------------------------------------------------------------------------

  @Test
  void formatCharSequenceAcceptsStringBuilder() throws UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    assertThat(formatter.format((CharSequence) "== Title =="))
        .isEqualTo("== Title" + System.lineSeparator());
  }

  @Test
  void formatCharSequenceProducesSameResultAsFormatString() throws UnsupportedLineEndingException {
    String input = "== Title ==\n\nSome text.";
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    assertThat(formatter.format((CharSequence) input)).isEqualTo(formatter.format(input));
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatCharSequenceNullThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format((CharSequence) null))
        .isInstanceOf(NullPointerException.class);
  }

  // -------------------------------------------------------------------------
  // format(byte[])
  // -------------------------------------------------------------------------

  @Test
  void formatBytesAppliesTransformationsAndPreservesUtf8() throws Exception {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    byte[] input = "== Title ==\n".getBytes(StandardCharsets.UTF_8);
    byte[] output = formatter.format(input);
    assertThat(new String(output, StandardCharsets.UTF_8)).isEqualTo("== Title\n");
  }

  @Test
  void formatBytesRoundTripsUtf8Content() throws Exception {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingWhitespace(true).build());
    String text = "= Ünïcödé Héading\n\nContent with spëcial chars.   \n";
    byte[] input = text.getBytes(StandardCharsets.UTF_8);
    byte[] output = formatter.format(input);
    assertThat(new String(output, StandardCharsets.UTF_8))
        .isEqualTo("= Ünïcödé Héading\n\nContent with spëcial chars.\n");
  }

  @Test
  void formatBytesWithMixedLineEndingsThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    byte[] input = "line1\nline2\r\nline3".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> formatter.format(input))
        .isInstanceOf(UnsupportedLineEndingException.class);
  }

  @Test
  void formatBytesRejectsBinaryInput() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    byte[] input = allByteValues();
    assertThatThrownBy(() -> formatter.format(input)).isInstanceOf(NonTextInputException.class);
  }

  @Test
  void formatBytesRejectsTextWithEscapeCharacter() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    byte[] input = "= Title\n\n\u001B[31mred\u001B[0m text\n".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> formatter.format(input)).isInstanceOf(NonTextInputException.class);
  }

  @Test
  void formatBytesRejectsTextWithNulCharacter() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    byte[] input = "= Title\n\nSome\u0000text\n".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> formatter.format(input)).isInstanceOf(NonTextInputException.class);
  }

  @Test
  void formatBytesAcceptsUtf16WithByteOrderMark() throws Exception {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingWhitespace(true).build());
    byte[] input = "= Title  \n\nSome text.\n".getBytes(StandardCharsets.UTF_16);
    byte[] output = formatter.format(input);
    assertThat(output).isEqualTo("= Title\n\nSome text.\n".getBytes(StandardCharsets.UTF_16));
  }

  @Test
  void formatBytesAcceptsIso88591() throws Exception {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingWhitespace(true).build());
    String text = "= Überschrift\n\nDer Bär läuft über die Straße und grüßt die Möwe.  \n";
    byte[] output = formatter.format(text.getBytes(StandardCharsets.ISO_8859_1));
    assertThat(output)
        .isEqualTo(
            "= Überschrift\n\nDer Bär läuft über die Straße und grüßt die Möwe.\n"
                .getBytes(StandardCharsets.ISO_8859_1));
  }

  @Test
  void formatBytesAcceptsWindows1252() throws Exception {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingWhitespace(true).build());
    Charset windows1252 = Charset.forName("windows-1252");
    String text = "= Preise\n\nDas „Angebot“ kostet 20 € – oder 25 € mit Versand.  \n";
    byte[] output = formatter.format(text.getBytes(windows1252));
    assertThat(output)
        .isEqualTo(
            "= Preise\n\nDas „Angebot“ kostet 20 € – oder 25 € mit Versand.\n"
                .getBytes(windows1252));
  }

  @Test
  void formatStreamRejectsBinaryInput() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    ByteArrayInputStream in = new ByteArrayInputStream(allByteValues());
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    assertThatThrownBy(() -> formatter.format(in, out)).isInstanceOf(NonTextInputException.class);
  }

  private static byte[] allByteValues() {
    byte[] bytes = new byte[256];
    for (int i = 0; i < bytes.length; i++) {
      bytes[i] = (byte) i;
    }
    return bytes;
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatBytesNullThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format((byte[]) null))
        .isInstanceOf(NullPointerException.class);
  }

  // -------------------------------------------------------------------------
  // format(InputStream, OutputStream)
  // -------------------------------------------------------------------------

  @Test
  void formatStreamWritesFormattedOutput() throws IOException, UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    byte[] input = "== Title ==\n".getBytes(StandardCharsets.UTF_8);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    formatter.format(new ByteArrayInputStream(input), out);
    assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("== Title\n");
  }

  @Test
  void formatStreamPreservesLineEndings() throws IOException, UnsupportedLineEndingException {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().collapseConsecutiveBlankLines(true).build());
    byte[] input = "line1\r\n\r\n\r\nline2".getBytes(StandardCharsets.UTF_8);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    formatter.format(new ByteArrayInputStream(input), out);
    assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("line1\r\n\r\nline2\r\n");
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatStreamNullInputThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format((InputStream) null, new ByteArrayOutputStream()))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatStreamNullOutputThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(
            () -> formatter.format(new ByteArrayInputStream(new byte[0]), (OutputStream) null))
        .isInstanceOf(NullPointerException.class);
  }

  // -------------------------------------------------------------------------
  // format(Collection<String>)
  // -------------------------------------------------------------------------

  @Test
  void formatCollectionAppliesTransformations() {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder().removeTrailingHeaderEqualsSign(true).build());
    assertThat(formatter.format(List.of("== Title =="))).containsExactly("== Title");
  }

  @Test
  void formatCollectionReturnsNewList() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    List<String> input = List.of("line1", "line2");
    List<String> result = formatter.format(input);
    assertThat(result).isNotSameAs(input).containsExactlyElementsOf(input);
  }

  @Test
  void formatCollectionEmptyInputReturnsEmptyList() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThat(formatter.format(List.of())).isEmpty();
  }

  @Test
  void formatCollectionMultipleLinesFormatted() {
    AsciidocFormatter formatter =
        new AsciidocFormatter(
            AsciidocFormatterConfig.builder()
                .normalizeListBullets(true)
                .removeTrailingWhitespace(true)
                .build());
    assertThat(formatter.format(List.of("- item one   ", "- item two   ")))
        .containsExactly("* item one", "* item two");
  }

  @Test
  // The test breaks the nullness contract on purpose, to check the run-time precondition.
  @SuppressWarnings("NullAway")
  void formatCollectionNullThrows() {
    AsciidocFormatter formatter = new AsciidocFormatter(AsciidocFormatterConfig.builder().build());
    assertThatThrownBy(() -> formatter.format((Collection<String>) null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void reproductionOfTrailingNewlineIssue() throws UnsupportedLineEndingException {
    AsciidocFormatterConfig config = AsciidocFormatterConfig.builder().build();
    AsciidocFormatter formatter = new AsciidocFormatter(config);

    String input = "line1\n";
    String output = formatter.format(input);

    assertThat(output).isEqualTo("line1\n");
  }

  @Test
  void ensuresTrailingNewlineAddedIfMissing() throws UnsupportedLineEndingException {
    AsciidocFormatterConfig config = AsciidocFormatterConfig.builder().build();
    AsciidocFormatter formatter = new AsciidocFormatter(config);

    String input = "line1";
    String output = formatter.format(input);

    assertThat(output).isEqualTo("line1" + System.lineSeparator());
  }

  // -------------------------------------------------------------------------
  // Helpers
  // -------------------------------------------------------------------------

  private static void testResource(
      String beforeRes, String afterRes, AsciidocFormatterConfig config)
      throws IOException, URISyntaxException, UnsupportedLineEndingException {
    String before = readResource(beforeRes);
    String after = readResource(afterRes);
    assertThat(new AsciidocFormatter(config).format(before)).isEqualTo(after);
  }

  private static AsciidocFormatterConfig listBulletsConfig(ListBullet bullet) {
    return AsciidocFormatterConfig.builder().normalizeListBullets(true).listBullet(bullet).build();
  }

  private static String readResource(String path) throws IOException, URISyntaxException {
    Path p = Paths.get(ClassLoader.getSystemResource(path).toURI());
    return Files.readString(p, StandardCharsets.UTF_8);
  }

  private static String normalizeHtml(String html) {
    return html.replaceAll("\\s+", " ").trim();
  }
}
