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

import com.ibm.icu.text.CharsetDetector;
import com.ibm.icu.text.CharsetMatch;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * Command-line interface for the AsciiDoc formatter.
 *
 * <p>Accepts one or more AsciiDoc files as arguments and applies the configured transformations.
 * When no files are given, input is read from {@code stdin} and the result is written to {@code
 * stdout}.
 *
 * <p>Use {@code -c} / {@code --check} to verify formatting without modifying files, or {@code -w} /
 * {@code --write} to write changes back in place.
 */
@Command(
    name = "adocfmt",
    mixinStandardHelpOptions = true,
    version = "0.3.2",
    description = "An opinionated AsciiDoc formatter.",
    exitCodeOnExecutionException = 2)
public class AsciidocFormatterCli implements Callable<Integer> {

  @Option(
      names = {"-c", "--check"},
      description =
          "Check if files are formatted without modifying them. Print a diff and exit with 1 if any file would change.")
  private boolean check;

  @Option(
      names = {"-w", "--write"},
      description = "Write formatted content back to files.")
  private boolean write;

  @Option(
      names = {"-nsh", "--normalize-setext-headings"},
      defaultValue = "true",
      description = "Normalize setext headings to ATX. Default: ${DEFAULT-VALUE}")
  private boolean normalizeSetextHeadings;

  @Option(
      names = {"-cbl", "--collapse-blank-lines"},
      defaultValue = "true",
      description = "Collapse consecutive blank lines. Default: ${DEFAULT-VALUE}")
  private boolean collapseBlankLines;

  @Option(
      names = {"-ols", "--one-sentence-per-line"},
      defaultValue = "true",
      description = "One sentence per line. Default: ${DEFAULT-VALUE}")
  private boolean oneSentencePerLine;

  @Option(
      names = {"-nbd", "--normalize-block-delimiters"},
      defaultValue = "true",
      description = "Normalize block delimiters. Default: ${DEFAULT-VALUE}")
  private boolean normalizeBlockDelimiters;

  @Option(
      names = {"-rthe", "--remove-trailing-header-equals"},
      defaultValue = "true",
      description = "Remove trailing header equals sign. Default: ${DEFAULT-VALUE}")
  private boolean removeTrailingHeaderEquals;

  @Option(
      names = {"-tc", "--title-case"},
      defaultValue = "false",
      description = "Apply title case to headings. Default: ${DEFAULT-VALUE}")
  private boolean titleCase;

  @Option(
      names = {"-rtrw", "--remove-trailing-whitespace"},
      defaultValue = "true",
      description = "Remove trailing whitespace. Default: ${DEFAULT-VALUE}")
  private boolean removeTrailingWhitespace;

  @Option(
      names = {"-nlb", "--normalize-list-bullets"},
      defaultValue = "false",
      description = "Normalize list bullets. Default: ${DEFAULT-VALUE}")
  private boolean normalizeListBullets;

  @Option(
      names = {"-nolm", "--normalize-ordered-list-markers"},
      defaultValue = "false",
      description = "Normalize ordered list markers. Default: ${DEFAULT-VALUE}")
  private boolean normalizeOrderedListMarkers;

  @Option(
      names = {"-ehlb", "--ensure-heading-blank-lines"},
      defaultValue = "true",
      description = "Ensure blank lines around headings. Default: ${DEFAULT-VALUE}")
  private boolean ensureHeadingBlankLines;

  @Option(
      names = {"-esd", "--ensure-source-delimiters"},
      defaultValue = "false",
      description = "Ensure source delimiters. Default: ${DEFAULT-VALUE}")
  private boolean ensureSourceDelimiters;

  @Option(
      names = {"-ft", "--format-tables"},
      defaultValue = "true",
      description = "Format tables. Default: ${DEFAULT-VALUE}")
  private boolean formatTables;

  @Option(
      names = {"-tl", "--table-layout"},
      defaultValue = "AUTO",
      description = "Table layout (AUTO, EXPANDED, PRESERVE). Default: ${DEFAULT-VALUE}")
  private org.drjekyll.adocfmt.TableLayout tableLayout;

  @Option(
      names = {"-tmlw", "--table-max-line-width"},
      defaultValue = "120",
      description = "Max line width for tables. Default: ${DEFAULT-VALUE}")
  private int tableMaxLineWidth;

  @Option(
      names = {"-tbl", "--table-blank-lines"},
      defaultValue = "ALL",
      description =
          "Blank lines in tables (NONE, HEADER, ALL, PRESERVE). Default: ${DEFAULT-VALUE}")
  private org.drjekyll.adocfmt.TableBlankLines tableBlankLines;

  @Parameters(description = "Files to format. If empty, reads from stdin.")
  private List<Path> files = new ArrayList<>();

  /**
   * Main entry point for the CLI.
   *
   * @param args command-line arguments forwarded to picocli
   */
  public static void main(String[] args) {
    System.exit(run(new AsciidocFormatterCli(), args));
  }

  /**
   * Runs the command and returns its exit status.
   *
   * <p>Exceptions thrown while formatting are mapped to {@code 2} by picocli ({@code
   * exitCodeOnExecutionException}). JVM errors such as {@link StackOverflowError} are not caught by
   * picocli, so they are mapped to {@code 2} here; otherwise the JVM would exit with {@code 1},
   * which means "files would change" in {@code --check} mode.
   *
   * @param cli the command to run
   * @param args command-line arguments forwarded to picocli
   * @return the exit status
   */
  @SuppressWarnings("java:S1181") // catching Error is intended: it must not exit with status 1
  static int run(AsciidocFormatterCli cli, String... args) {
    try {
      return new CommandLine(cli).execute(args);
    } catch (Error e) {
      e.printStackTrace();
      return 2;
    }
  }

  /**
   * Executes the formatter according to the parsed options and file arguments.
   *
   * @return {@code 0} on success, {@code 1} if {@code --check} detected unformatted files, or
   *     {@code 2} if an error occurred while processing a file
   */
  @Override
  public Integer call() {
    AsciidocFormatterConfig config = createConfig();

    if (files.isEmpty()) {
      return handleStdin(config);
    }

    List<Path> resolvedFiles;
    try {
      resolvedFiles = expandToFiles(files);
    } catch (IOException e) {
      System.err.println("Error expanding paths: " + e.getMessage());
      return 2;
    }

    boolean anyChanged = false;
    for (Path file : resolvedFiles) {
      try {
        if (!Files.exists(file)) {
          System.err.println("File not found: " + file);
          return 2;
        }
        if (!Files.isReadable(file)) {
          System.err.println("Not readable: " + file);
          return 2;
        }
        if (write && !Files.isWritable(file)) {
          System.err.println("Not writable: " + file);
          return 2;
        }
        if (processFile(file, config, resolvedFiles.size())) {
          anyChanged = true;
        }
      } catch (IOException | UnsupportedLineEndingException e) {
        System.err.println("Error processing " + file + ": " + e.getMessage());
        return 2;
      }
    }

    if (check && anyChanged) {
      return 1;
    }

    return 0;
  }

  private AsciidocFormatterConfig createConfig() {
    AsciidocFormatterConfig.AsciidocFormatterConfigBuilder builder =
        AsciidocFormatterConfig.builder()
            .normalizeSetextHeadings(normalizeSetextHeadings)
            .collapseConsecutiveBlankLines(collapseBlankLines)
            .oneSentencePerLine(oneSentencePerLine)
            .normalizeBlockDelimiters(normalizeBlockDelimiters)
            .removeTrailingHeaderEqualsSign(removeTrailingHeaderEquals)
            .titleCase(titleCase)
            .removeTrailingWhitespace(removeTrailingWhitespace)
            .normalizeListBullets(normalizeListBullets)
            .normalizeOrderedListMarkers(normalizeOrderedListMarkers)
            .ensureHeadingBlankLines(ensureHeadingBlankLines)
            .ensureSourceDelimiters(ensureSourceDelimiters)
            .formatTables(formatTables)
            .tableLayout(tableLayout)
            .tableMaxLineWidth(tableMaxLineWidth)
            .tableBlankLines(tableBlankLines);
    return builder.build();
  }

  private int handleStdin(AsciidocFormatterConfig config) {
    try {
      new AsciidocFormatter(config).format(System.in, System.out);
    } catch (IOException | UnsupportedLineEndingException e) {
      System.err.println("Error processing input: " + e.getMessage());
      return 2;
    }
    return 0;
  }

  private boolean processFile(Path file, AsciidocFormatterConfig config, int totalFiles)
      throws IOException, UnsupportedLineEndingException {
    byte[] original = Files.readAllBytes(file);
    Charset charset = toCharset(new CharsetDetector().setText(original).detect(), file);
    String originalText = new String(original, charset);
    String formattedText = new AsciidocFormatter(config).format(originalText);
    byte[] formatted = formattedText.getBytes(charset);

    boolean changed = !Arrays.equals(original, formatted);

    if (changed) {
      if (write) {
        Files.write(file, formatted);
        System.out.println("Formatted " + file);
      } else if (check) {
        System.out.print(
            new DiffRenderer(CommandLine.Help.Ansi.AUTO.enabled())
                .render(file.toString(), originalText, formattedText));
      } else {
        if (totalFiles == 1) {
          System.out.write(formatted);
        } else {
          System.out.println("Would format " + file + " (use -w to write)");
        }
      }
    }
    return changed;
  }

  /**
   * Returns the charset of a detection result.
   *
   * @throws IOException if no charset could be detected, for example for binary input, or the
   *     detected charset is not supported by the JVM
   */
  static Charset toCharset(CharsetMatch match, Path file) throws IOException {
    if (match == null) {
      throw new IOException("Cannot detect the charset of " + file);
    }
    try {
      return Charset.forName(match.getName());
    } catch (IllegalArgumentException e) {
      throw new UnsupportedEncodingException(match.getName());
    }
  }

  private List<Path> expandToFiles(List<Path> paths) throws IOException {
    List<Path> result = new ArrayList<>();
    for (Path path : paths) {
      if (Files.isDirectory(path)) {
        try (Stream<Path> stream = Files.walk(path)) {
          stream
              .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
              .filter(p -> hasAdocExtension(p.getFileName().toString()))
              .sorted()
              .forEach(result::add);
        } catch (UncheckedIOException e) {
          throw e.getCause();
        }
      } else {
        result.add(path);
      }
    }
    return result;
  }

  private static boolean hasAdocExtension(String filename) {
    String lower = filename.toLowerCase(Locale.ROOT);
    return lower.endsWith(".adoc") || lower.endsWith(".asciidoc");
  }
}
