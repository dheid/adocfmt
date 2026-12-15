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

import lombok.Builder;
import lombok.Value;

/**
 * Immutable configuration controlling which formatting transformations the {@link
 * AsciidocFormatter} applies.
 *
 * <p>Create instances via the generated {@code builder()} method.
 */
// Lombok copies each field comment to the getter and the builder method; it moves the @param line
// to the builder method and the @return line to the getter.
@Builder
@Value
// The public API is one flat, immutable list of independent options, one field each; grouping them
// would break every caller, so the number of options is not a design smell here.
@SuppressWarnings("PMD.TooManyFields")
public class AsciidocFormatterConfig {

  /**
   * Whether to convert setext-style headings (underline with {@code =} or {@code -}) to ATX-style
   * ({@code =} prefix).
   *
   * @param normalizeSetextHeadings {@code true} to convert setext-style headings
   * @return {@code true} if setext-style headings are converted
   */
  boolean normalizeSetextHeadings;

  /**
   * Whether to collapse runs of more than one consecutive blank line into a single blank line.
   *
   * @param collapseConsecutiveBlankLines {@code true} to collapse consecutive blank lines
   * @return {@code true} if consecutive blank lines are collapsed
   */
  boolean collapseConsecutiveBlankLines;

  /**
   * Whether to reflow paragraph text so that each sentence starts on its own line.
   *
   * @param oneSentencePerLine {@code true} to start each sentence on its own line
   * @return {@code true} if each sentence starts on its own line
   */
  boolean oneSentencePerLine;

  /**
   * Whether to normalise block delimiter lines to exactly four characters (e.g. {@code ----}).
   *
   * @param normalizeBlockDelimiters {@code true} to normalise block delimiter lines
   * @return {@code true} if block delimiter lines are normalised
   */
  boolean normalizeBlockDelimiters;

  /**
   * Whether to remove trailing {@code =} signs from ATX headings (e.g. {@code == Title ==} → {@code
   * == Title}).
   *
   * @param removeTrailingHeaderEqualsSign {@code true} to remove trailing {@code =} signs
   * @return {@code true} if trailing {@code =} signs are removed
   */
  boolean removeTrailingHeaderEqualsSign;

  /**
   * Whether to apply title-case formatting to section headings and block titles.
   *
   * @param titleCase {@code true} to apply title case
   * @return {@code true} if title case is applied
   */
  boolean titleCase;

  /**
   * Whether to strip trailing ASCII whitespace from every line.
   *
   * @param removeTrailingWhitespace {@code true} to strip trailing whitespace
   * @return {@code true} if trailing whitespace is stripped
   */
  boolean removeTrailingWhitespace;

  /**
   * Whether to normalise unordered list bullets to the bullet set by {@code listBullet}.
   *
   * @param normalizeListBullets {@code true} to normalise list bullets
   * @return {@code true} if list bullets are normalised
   */
  boolean normalizeListBullets;

  /**
   * The bullet that list bullet normalisation gives unordered list items; it takes effect only when
   * {@code normalizeListBullets} is set.
   *
   * @param listBullet the bullet; default {@link ListBullet#ASTERISK}
   * @return the bullet
   */
  ListBullet listBullet;

  /**
   * Whether to replace explicit ordered-list numbers ({@code 1. }, {@code 2. }, …) with the
   * AsciiDoc auto-numbering marker {@code . }.
   *
   * @param normalizeOrderedListMarkers {@code true} to replace explicit ordered-list numbers
   * @return {@code true} if explicit ordered-list numbers are replaced
   */
  boolean normalizeOrderedListMarkers;

  /**
   * Whether to ensure each section heading is surrounded by exactly one blank line.
   *
   * @param ensureHeadingBlankLines {@code true} to surround headings with one blank line
   * @return {@code true} if headings are surrounded with one blank line
   */
  boolean ensureHeadingBlankLines;

  /**
   * Whether to wrap bare {@code [source]} or {@code [listing]} attribute lines in {@code ----}
   * delimiters when they are missing.
   *
   * @param ensureSourceDelimiters {@code true} to add missing delimiters
   * @return {@code true} if missing delimiters are added
   */
  boolean ensureSourceDelimiters;

  /**
   * Whether to format AsciiDoc tables.
   *
   * @param formatTables {@code true} to format tables; default {@code true}
   * @return {@code true} if tables are formatted
   */
  boolean formatTables;

  /**
   * The layout to use for tables.
   *
   * @param tableLayout the table layout; default {@link TableLayout#AUTO}
   * @return the table layout
   */
  TableLayout tableLayout;

  /**
   * The maximum line width for compact table layout.
   *
   * @param tableMaxLineWidth the maximum line width; default 120
   * @return the maximum line width
   */
  int tableMaxLineWidth;

  /**
   * The blank line mode for tables.
   *
   * @param tableBlankLines the blank line mode; default {@link TableBlankLines#ALL}
   * @return the blank line mode
   */
  TableBlankLines tableBlankLines;

  /**
   * Builds an {@link AsciidocFormatterConfig}; every option left unset keeps its default ({@code
   * false} for the switches without one).
   */
  // Lombok adds the remaining fields and the setter methods. The defaults and the two methods below
  // are written by hand because Lombok cannot give generated ones the Javadoc the public API needs.
  // False positive: Lombok gives all fields it adds to this class the source position of @Builder,
  // so Error Prone takes them for one declaration of several variables.
  @SuppressWarnings({
    "MultiVariableDeclaration",
    // False positive: PMD does not see that the setters Lombok generates assign these fields.
    "PMD.ImmutableField"
  })
  public static class AsciidocFormatterConfigBuilder {

    private static final int DEFAULT_TABLE_MAX_LINE_WIDTH = 120;

    private ListBullet listBullet = ListBullet.ASTERISK;

    private boolean formatTables = true;

    private TableLayout tableLayout = TableLayout.AUTO;

    private int tableMaxLineWidth = DEFAULT_TABLE_MAX_LINE_WIDTH;

    private TableBlankLines tableBlankLines = TableBlankLines.ALL;

    /**
     * Creates the configuration from the options set so far.
     *
     * @return a new immutable configuration
     */
    public AsciidocFormatterConfig build() {
      return new AsciidocFormatterConfig(
          normalizeSetextHeadings,
          collapseConsecutiveBlankLines,
          oneSentencePerLine,
          normalizeBlockDelimiters,
          removeTrailingHeaderEqualsSign,
          titleCase,
          removeTrailingWhitespace,
          normalizeListBullets,
          listBullet,
          normalizeOrderedListMarkers,
          ensureHeadingBlankLines,
          ensureSourceDelimiters,
          formatTables,
          tableLayout,
          tableMaxLineWidth,
          tableBlankLines);
    }
  }

  /**
   * Starts a configuration with every option at its default.
   *
   * @return a new builder
   */
  public static AsciidocFormatterConfigBuilder builder() {
    return new AsciidocFormatterConfigBuilder();
  }
}
