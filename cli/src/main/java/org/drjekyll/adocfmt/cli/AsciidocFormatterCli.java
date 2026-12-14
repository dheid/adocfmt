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
import java.math.BigInteger;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.TableBlankLines;
import org.drjekyll.adocfmt.TableLayout;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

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
    version = "0.3.2", // x-release-please-version
    description = "An opinionated AsciiDoc formatter.",
    exitCodeOnExecutionException = 2)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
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
  private TableLayout tableLayout;

  @Option(
      names = {"-tmlw", "--table-max-line-width"},
      defaultValue = "120",
      description = "Max line width for tables (minimum 1). Default: ${DEFAULT-VALUE}")
  private String tableMaxLineWidth;

  @Spec private CommandSpec spec;

  @Option(
      names = {"-tbl", "--table-blank-lines"},
      defaultValue = "ALL",
      description =
          "Blank lines in tables (NONE, HEADER, ALL, PRESERVE). Default: ${DEFAULT-VALUE}")
  private TableBlankLines tableBlankLines;

  @Parameters(description = "Files to format. If empty, reads from stdin.")
  private List<Path> files = new ArrayList<>();

  private final AtomicFileWriter fileWriter;

  /** Creates the command with the atomic file writer used for {@code --write}. */
  public AsciidocFormatterCli() {
    this(new AtomicFileWriter());
  }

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
  // Catching Error is intended: it must not exit with status 1.
  @SuppressWarnings({"java:S1181", "PMD.AvoidCatchingGenericException"})
  static int run(AsciidocFormatterCli cli, String... args) {
    try {
      return new CommandLine(cli).execute(args);
    } catch (Error e) {
      e.printStackTrace(System.err);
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
    int maxLineWidth = parseTableMaxLineWidth();
    if (maxLineWidth < 1) {
      return 2;
    }
    AsciidocFormatterConfig config = createConfig(maxLineWidth);

    if (files.isEmpty()) {
      return handleStdin(config);
    }

    boolean anyChanged = false;
    try {
      List<Path> resolvedFiles = expandToFiles(files);
      for (Path file : resolvedFiles) {
        checkAccess(file);
        if (processFile(file, config, resolvedFiles.size())) {
          anyChanged = true;
        }
      }
    } catch (FileProcessingException e) {
      System.err.println(e.errorLine());
      return 2;
    }

    if (check && anyChanged) {
      return 1;
    }

    return 0;
  }

  /**
   * Parses {@code --table-max-line-width}. The option is declared as text so that a number that
   * does not fit into an {@code int} is reported as out of range instead of as a syntax error.
   *
   * @return the width, or {@code -1} if it is out of range and the error has been printed
   * @throws ParameterException if the value is not a number
   */
  private int parseTableMaxLineWidth() {
    BigInteger width;
    try {
      width = new BigInteger(tableMaxLineWidth);
    } catch (NumberFormatException e) {
      throw new ParameterException(
          spec.commandLine(),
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

  private AsciidocFormatterConfig createConfig(int maxLineWidth) {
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
            .tableMaxLineWidth(maxLineWidth)
            .tableBlankLines(tableBlankLines);
    return builder.build();
  }

  private static int handleStdin(AsciidocFormatterConfig config) {
    try {
      new AsciidocFormatter(config).format(System.in, System.out);
    } catch (IOException e) {
      System.err.println(
          ErrorMessages.format(ErrorMessages.STANDARD_INPUT, ErrorMessages.readFailure(e)));
      return 2;
    } catch (UnsupportedLineEndingException e) {
      System.err.println(
          ErrorMessages.format(ErrorMessages.STANDARD_INPUT, ErrorMessages.MIXED_LINE_ENDINGS));
      return 2;
    }
    return 0;
  }

  private void checkAccess(Path file) throws FileProcessingException {
    if (!Files.exists(file)) {
      throw new FileProcessingException(file.toString(), ErrorMessages.NO_SUCH_FILE);
    }
    if (!Files.isReadable(file)) {
      throw new FileProcessingException(
          file.toString(), "cannot read: " + ErrorMessages.PERMISSION_DENIED);
    }
    if (write && !(Files.isWritable(file) && isTargetDirectoryWritable(file))) {
      throw new FileProcessingException(
          file.toString(), "cannot write: " + ErrorMessages.PERMISSION_DENIED);
    }
  }

  /** Checks the directory {@link AtomicFileWriter} creates its temporary file in. */
  private static boolean isTargetDirectoryWritable(Path file) throws FileProcessingException {
    try {
      return Files.isWritable(AtomicFileWriter.targetDirectory(file));
    } catch (IOException e) {
      throw new FileProcessingException(file.toString(), ErrorMessages.writeFailure(e), e);
    }
  }

  private boolean processFile(Path file, AsciidocFormatterConfig config, int totalFiles)
      throws FileProcessingException {
    byte[] original;
    Charset charset;
    try {
      original = Files.readAllBytes(file);
      charset = toCharset(new CharsetDetector().setText(original).detect());
    } catch (IOException e) {
      throw new FileProcessingException(
          ErrorMessages.fileOf(e, file), ErrorMessages.readFailure(e), e);
    }
    String originalText = new String(original, charset);
    String formattedText;
    try {
      formattedText = new AsciidocFormatter(config).format(originalText);
    } catch (UnsupportedLineEndingException e) {
      throw new FileProcessingException(file.toString(), ErrorMessages.MIXED_LINE_ENDINGS, e);
    }
    byte[] formatted = formattedText.getBytes(charset);

    boolean changed = !Arrays.equals(original, formatted);

    if (changed) {
      if (write) {
        try {
          fileWriter.write(file, formatted);
        } catch (IOException e) {
          // Names the operand, not the temporary file the exception may refer to.
          throw new FileProcessingException(file.toString(), ErrorMessages.writeFailure(e), e);
        }
        System.out.println("Formatted " + file);
      } else if (check) {
        System.out.print(
            new DiffRenderer(CommandLine.Help.Ansi.AUTO.enabled())
                .render(file.toString(), originalText, formattedText));
      } else {
        if (totalFiles == 1) {
          System.out.write(formatted, 0, formatted.length);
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
   * @throws UndetectableCharsetException if no charset could be detected, for example for binary
   *     input
   * @throws UnsupportedEncodingException if the detected charset is not supported by the JVM
   */
  static Charset toCharset(@Nullable CharsetMatch match) throws IOException {
    if (match == null) {
      throw new UndetectableCharsetException();
    }
    try {
      return Charset.forName(match.getName());
    } catch (IllegalArgumentException e) {
      UnsupportedEncodingException unsupported = new UnsupportedEncodingException(match.getName());
      unsupported.initCause(e);
      throw unsupported;
    }
  }

  private static List<Path> expandToFiles(List<Path> paths) throws FileProcessingException {
    List<Path> result = new ArrayList<>();
    for (Path path : paths) {
      if (Files.isDirectory(path)) {
        try (Stream<Path> stream = Files.walk(path)) {
          stream
              .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
              .filter(
                  p -> hasAdocExtension(Objects.requireNonNull(p.getFileName(), "name").toString()))
              .sorted()
              .forEach(result::add);
        } catch (UncheckedIOException e) {
          throw walkFailure(e, path);
        } catch (IOException e) {
          throw walkFailure(e, path);
        }
      } else {
        result.add(path);
      }
    }
    return result;
  }

  /** A failure while the walk is consumed arrives wrapped; reports the I/O error inside. */
  private static FileProcessingException walkFailure(UncheckedIOException e, Path directory) {
    return walkFailure(Objects.requireNonNull(e.getCause(), "cause"), directory);
  }

  private static FileProcessingException walkFailure(IOException e, Path directory) {
    return new FileProcessingException(
        ErrorMessages.fileOf(e, directory), ErrorMessages.walkFailure(e), e);
  }

  private static boolean hasAdocExtension(String filename) {
    String lower = filename.toLowerCase(Locale.ROOT);
    return lower.endsWith(".adoc") || lower.endsWith(".asciidoc");
  }
}
