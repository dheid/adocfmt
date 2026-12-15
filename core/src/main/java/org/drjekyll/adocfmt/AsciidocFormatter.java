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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.drjekyll.adocfmt.internal.BlankLinesCollapser;
import org.drjekyll.adocfmt.internal.FrontMatter;
import org.drjekyll.adocfmt.internal.HeadingBlankLinesEnsurer;
import org.drjekyll.adocfmt.internal.ListBulletsNormalizer;
import org.drjekyll.adocfmt.internal.OneSentencePerLineApplier;
import org.drjekyll.adocfmt.internal.OrderedListMarkerNormalizer;
import org.drjekyll.adocfmt.internal.SourceDelimiter;
import org.drjekyll.adocfmt.internal.TableNormalizer;
import org.drjekyll.adocfmt.internal.TextDecoder;
import org.drjekyll.adocfmt.internal.block.BlockNormalizer;
import org.drjekyll.adocfmt.internal.block.FormattingOffRegions;
import org.drjekyll.adocfmt.internal.block.VerbatimBlocks;
import org.drjekyll.adocfmt.internal.line.PerLineTransformer;
import org.drjekyll.adocfmt.internal.setext.SetextHeadingsNormalizer;
import org.jspecify.annotations.NonNull;

/**
 * Entry point for formatting AsciiDoc source documents.
 *
 * <p>Construct with an {@link AsciidocFormatterConfig} to control which transformations are
 * applied, then call one of the {@code format} overloads. All overloads are stateless; the same
 * instance may be reused concurrently.
 */
public class AsciidocFormatter {

  private final AsciidocFormatterConfig config;

  /**
   * Creates a formatter that applies the transformations {@code config} switches on.
   *
   * @param config the transformations to apply
   */
  // Written by hand: Lombok cannot give a generated constructor the Javadoc the public API needs.
  @SuppressWarnings("PMD.UseLombokConstructor")
  public AsciidocFormatter(AsciidocFormatterConfig config) {
    this.config = config;
  }

  /**
   * Formats AsciiDoc content read from {@code inputStream} and writes the result to {@code
   * outputStream}.
   *
   * @param inputStream the source to read; must not be {@code null}
   * @param outputStream the destination to write; must not be {@code null}
   * @throws IOException if an I/O error occurs
   * @throws NonTextInputException if the input is not text, see {@link #format(byte[])}
   * @throws UnsupportedLineEndingException if the input contains mixed line endings
   */
  public void format(InputStream inputStream, OutputStream outputStream)
      throws IOException, UnsupportedLineEndingException {
    Objects.requireNonNull(inputStream, "inputStream is marked non-null but is null");
    Objects.requireNonNull(outputStream, "outputStream is marked non-null but is null");
    outputStream.write(format(inputStream.readAllBytes()));
  }

  /**
   * Formats raw AsciiDoc bytes, preserving the original charset encoding.
   *
   * <p>The charset is auto-detected from the byte content; the returned bytes use the same
   * encoding. Input that is not text is rejected rather than formatted, because a charset can be
   * detected even for binary data.
   *
   * @param input the raw AsciiDoc bytes; must not be {@code null}
   * @return the formatted bytes in the detected charset
   * @throws NonTextInputException if the input is not text: no charset can be detected, its bytes
   *     are invalid in the detected charset, or it contains a control character other than TAB, LF,
   *     VT, FF and CR
   * @throws UnsupportedEncodingException if the detected charset is not supported by the JVM
   * @throws UnsupportedLineEndingException if the input contains mixed line endings
   */
  public byte[] format(byte[] input)
      throws UnsupportedEncodingException, UnsupportedLineEndingException {
    Objects.requireNonNull(input, "input must not be null");
    Charset charset = TextDecoder.detectCharset(input);
    return format(TextDecoder.decode(input, charset)).getBytes(charset);
  }

  /**
   * Formats an AsciiDoc {@link CharSequence}.
   *
   * @param charSequence the source text; must not be {@code null}
   * @return the formatted text
   * @throws UnsupportedLineEndingException if the input contains mixed line endings
   */
  @NonNull
  public String format(CharSequence charSequence) throws UnsupportedLineEndingException {
    Objects.requireNonNull(charSequence, "charSequence is marked non-null but is null");
    return format(charSequence.toString());
  }

  /**
   * Formats an AsciiDoc string, preserving the original line ending style.
   *
   * @param str the source text; must not be {@code null}
   * @return the formatted text using the same line ending style as the input
   * @throws UnsupportedLineEndingException if the input contains mixed line endings
   */
  @NonNull
  public String format(String str) throws UnsupportedLineEndingException {
    Objects.requireNonNull(str, "str is marked non-null but is null");
    Optional<LineEnding> lineEndingOpt = LineEnding.determineLineEnding(str);

    String lineSeparator =
        lineEndingOpt.map(LineEnding::getLineEnding).orElse(System.lineSeparator());

    List<String> lines =
        lineEndingOpt
            .map(le -> Arrays.asList(le.getSplitPattern().split(str, -1)))
            .orElseGet(() -> List.of(str));

    String result = String.join(lineSeparator, format(lines));

    if (!result.isEmpty() && !result.endsWith(lineSeparator)) {
      result += lineSeparator;
    }

    return result;
  }

  /**
   * Formats a pre-split sequence of AsciiDoc lines by applying all enabled transformations.
   *
   * <p>Lines must not contain trailing line separators. Transformations are applied in the order
   * defined by the configuration. A front matter block at the start of the document (see {@link
   * FrontMatter}) is kept as it is; the lines after it are formatted as a document of their own.
   *
   * @param lines the lines to format; must not be {@code null}
   * @return the formatted lines (a new list; the input collection is not modified)
   */
  @NonNull
  public List<String> format(Collection<String> lines) {
    Objects.requireNonNull(lines, "lines is marked non-null but is null");
    List<String> all = new ArrayList<>(lines);
    int frontMatterLength = FrontMatter.length(all);
    List<String> result = new ArrayList<>(all.subList(0, frontMatterLength));
    result.addAll(formatDocument(all.subList(frontMatterLength, all.size())));
    return result;
  }

  private List<String> formatDocument(List<String> lines) {
    List<String> result = new ArrayList<>(lines);
    VerbatimBlocks verbatimBlocks = VerbatimBlocks.extract(result);
    FormattingOffRegions formattingOffRegions = FormattingOffRegions.extract(result);

    applyFormatting(result, config::isNormalizeSetextHeadings, SetextHeadingsNormalizer::new);
    applyFormatting(result, config::isEnsureSourceDelimiters, SourceDelimiter::new);
    applyFormatting(result, config::isNormalizeBlockDelimiters, BlockNormalizer::new);
    applyFormatting(
        result, config::isFormatTables, linesList -> new TableNormalizer(linesList, config));

    PerLineTransformer perLineTransformer = new PerLineTransformer(result, config);
    perLineTransformer.run();

    applyFormatting(
        result, config::isNormalizeOrderedListMarkers, OrderedListMarkerNormalizer::new);
    applyFormatting(result, config::isEnsureHeadingBlankLines, HeadingBlankLinesEnsurer::new);
    applyFormatting(
        result,
        config::isNormalizeListBullets,
        linesList -> new ListBulletsNormalizer(linesList, config.getListBullet()));
    applyFormatting(result, config::isOneSentencePerLine, OneSentencePerLineApplier::new);
    applyFormatting(result, config::isCollapseConsecutiveBlankLines, BlankLinesCollapser::new);

    formattingOffRegions.restore(result);
    verbatimBlocks.restore(result);
    return result;
  }

  private static void applyFormatting(
      List<String> lines,
      Supplier<Boolean> configSupplier,
      Function<List<String>, Runnable> formatterConstructor) {
    if (configSupplier.get()) {
      formatterConstructor.apply(lines).run();
    }
  }
}
