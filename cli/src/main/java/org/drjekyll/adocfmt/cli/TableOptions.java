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

import java.math.BigInteger;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.TableBlankLines;
import org.drjekyll.adocfmt.TableLayout;
import picocli.CommandLine;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

/** The options that control the formatting of tables. */
final class TableOptions {

  @Option(
      names = {"-ft", "--format-tables"},
      order = 10,
      defaultValue = "true",
      negatable = true,
      fallbackValue = "true",
      description = "Format AsciiDoc tables. Default: ${DEFAULT-VALUE}.")
  private boolean formatTables;

  @Option(
      names = {"-tl", "--table-layout"},
      order = 11,
      defaultValue = "AUTO",
      description = "Set the table layout (AUTO, EXPANDED, PRESERVE). Default: ${DEFAULT-VALUE}.")
  private TableLayout tableLayout;

  @Option(
      names = {"-tmlw", "--table-max-line-width"},
      order = 12,
      defaultValue = "120",
      description = "Set the max table line width (minimum 1). Default: ${DEFAULT-VALUE}.")
  private String tableMaxLineWidth;

  @Option(
      names = {"-tbl", "--table-blank-lines"},
      order = 13,
      defaultValue = "ALL",
      description =
          "Set blank lines in tables (NONE, HEADER, ALL, PRESERVE). Default: ${DEFAULT-VALUE}.")
  private TableBlankLines tableBlankLines;

  /**
   * Parses {@code --table-max-line-width}. The option is declared as text so that a number that
   * does not fit into an {@code int} is reported as out of range instead of as a syntax error.
   *
   * @param commandLine the command line to report a syntax error against
   * @return the width, or {@code -1} if it is out of range and the error has been printed
   * @throws ParameterException if the value is not a number
   */
  int parseMaxLineWidth(CommandLine commandLine) {
    BigInteger width;
    try {
      width = new BigInteger(tableMaxLineWidth);
    } catch (NumberFormatException e) {
      throw new ParameterException(
          commandLine,
          "Invalid value for option '--table-max-line-width': '"
              + tableMaxLineWidth
              + "' is not an int",
          e);
    }
    String limit = null;
    if (width.signum() < 1) {
      limit = "minimum 1";
    } else if (width.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
      limit = "maximum " + Integer.MAX_VALUE;
    }
    if (limit == null) {
      return width.intValue();
    }
    System.err.println(
        ErrorMessages.format(
            "--table-max-line-width",
            "value " + tableMaxLineWidth + " is out of range (" + limit + ")"));
    return -1;
  }

  void applyTo(AsciidocFormatterConfig.AsciidocFormatterConfigBuilder builder, int maxLineWidth) {
    builder
        .formatTables(formatTables)
        .tableLayout(tableLayout)
        .tableMaxLineWidth(maxLineWidth)
        .tableBlankLines(tableBlankLines);
  }
}
