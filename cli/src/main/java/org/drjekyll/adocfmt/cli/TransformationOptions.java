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
package org.drjekyll.adocfmt.cli;

import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.ListBullet;
import picocli.CommandLine.Option;

/** The options that switch single transformations on and off. */
final class TransformationOptions {

  @Option(
      names = {"-nsh", "--normalize-setext-headings"},
      order = 3,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Convert setext headings to ATX. Default: ${DEFAULT-VALUE}.")
  private boolean normalizeSetextHeadings;

  @Option(
      names = {"-cbl", "--collapse-blank-lines"},
      order = 4,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Collapse consecutive blank lines. Default: ${DEFAULT-VALUE}.")
  private boolean collapseBlankLines;

  @Option(
      names = {"-ols", "--one-sentence-per-line"},
      order = 5,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Write one sentence per line. Default: ${DEFAULT-VALUE}.")
  private boolean oneSentencePerLine;

  @Option(
      names = {"-nbd", "--normalize-block-delimiters"},
      order = 6,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Normalize block delimiters. Default: ${DEFAULT-VALUE}.")
  private boolean normalizeBlockDelimiters;

  @Option(
      names = {"-rthe", "--remove-trailing-header-equals"},
      order = 7,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Remove trailing header equals sign. Default: ${DEFAULT-VALUE}.")
  private boolean removeTrailingHeaderEquals;

  @Option(
      names = {"-tc", "--title-case"},
      order = 14,
      defaultValue = "false",
      negatable = true,
      fallbackValue = "true",
      description = "Apply title case to headings. Default: ${DEFAULT-VALUE}.")
  private boolean titleCase;

  @Option(
      names = {"-rtrw", "--remove-trailing-whitespace"},
      order = 8,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Remove trailing whitespace. Default: ${DEFAULT-VALUE}.")
  private boolean removeTrailingWhitespace;

  @Option(
      names = {"-nlb", "--normalize-list-bullets"},
      order = 15,
      defaultValue = "false",
      negatable = true,
      fallbackValue = "true",
      description = "Normalize list bullets. Default: ${DEFAULT-VALUE}.")
  private boolean normalizeListBullets;

  @Option(
      names = "--list-bullet",
      order = 16,
      defaultValue = "ASTERISK",
      description =
          "Set the bullet for --normalize-list-bullets (ASTERISK, HYPHEN). Default:"
              + " ${DEFAULT-VALUE}.")
  private ListBullet listBullet;

  @Option(
      names = {"-nolm", "--normalize-ordered-list-markers"},
      order = 17,
      defaultValue = "false",
      negatable = true,
      fallbackValue = "true",
      description = "Normalize ordered list markers. Default: ${DEFAULT-VALUE}.")
  private boolean normalizeOrderedListMarkers;

  @Option(
      names = {"-ehlb", "--ensure-heading-blank-lines"},
      order = 9,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Ensure blank lines around headings. Default: ${DEFAULT-VALUE}.")
  private boolean ensureHeadingBlankLines;

  @Option(
      names = {"-esd", "--ensure-source-delimiters"},
      order = 18,
      defaultValue = "false",
      negatable = true,
      fallbackValue = "true",
      description = "Add missing source block delimiters. Default: ${DEFAULT-VALUE}.")
  private boolean ensureSourceDelimiters;

  void applyTo(AsciidocFormatterConfig.AsciidocFormatterConfigBuilder builder) {
    builder
        .normalizeSetextHeadings(normalizeSetextHeadings)
        .collapseConsecutiveBlankLines(collapseBlankLines)
        .oneSentencePerLine(oneSentencePerLine)
        .normalizeBlockDelimiters(normalizeBlockDelimiters)
        .removeTrailingHeaderEqualsSign(removeTrailingHeaderEquals)
        .titleCase(titleCase)
        .removeTrailingWhitespace(removeTrailingWhitespace)
        .normalizeListBullets(normalizeListBullets)
        .listBullet(listBullet)
        .normalizeOrderedListMarkers(normalizeOrderedListMarkers)
        .ensureHeadingBlankLines(ensureHeadingBlankLines)
        .ensureSourceDelimiters(ensureSourceDelimiters);
  }
}
