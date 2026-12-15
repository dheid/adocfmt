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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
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
 * {@code --write} to write changes back in place. {@code -d} / {@code --debug} adds stack traces
 * and diagnostic details for bug reports.
 */
@Command(
    name = "adocfmt",
    mixinStandardHelpOptions = true,
    versionProvider = VersionProvider.class,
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
      names = {"-d", "--debug"},
      description = "Print stack traces and diagnostic details to stderr.")
  private boolean debug;

  @Mixin private final TransformationOptions transformations = new TransformationOptions();

  @Mixin private final TableOptions tables = new TableOptions();

  @Spec private CommandSpec spec;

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
      return new CommandLine(cli)
          .setParameterExceptionHandler(new UsageErrorHandler())
          .setExecutionExceptionHandler(
              (failure, commandLine, parseResult) -> cli.internalError(failure))
          .execute(args);
    } catch (Error e) {
      return cli.internalError(e);
    }
  }

  private int internalError(Throwable failure) {
    new Diagnostics(debug).internalError(failure);
    return 2;
  }

  /**
   * Executes the formatter according to the parsed options and file arguments.
   *
   * @return {@code 0} on success, {@code 1} if {@code --check} detected unformatted files, or
   *     {@code 2} if an error occurred while processing a file
   */
  @Override
  public Integer call() {
    int maxLineWidth = tables.parseMaxLineWidth(spec.commandLine());
    if (maxLineWidth < 1) {
      return 2;
    }
    AsciidocFormatterConfig config = createConfig(maxLineWidth);

    Diagnostics diagnostics = new Diagnostics(debug);
    if (files.isEmpty()) {
      return handleStdin(config, diagnostics);
    }

    boolean anyChanged = false;
    try {
      List<Path> resolvedFiles = AsciidocFiles.expand(files);
      FileProcessor processor = new FileProcessor(config, check, write, fileWriter, diagnostics);
      for (Path file : resolvedFiles) {
        if (processor.process(file, resolvedFiles.size())) {
          anyChanged = true;
        }
      }
    } catch (FileProcessingException e) {
      diagnostics.expectedError(e.errorLine(), e.getCause());
      return 2;
    }

    if (check && anyChanged) {
      return 1;
    }

    return 0;
  }

  private AsciidocFormatterConfig createConfig(int maxLineWidth) {
    AsciidocFormatterConfig.AsciidocFormatterConfigBuilder builder =
        AsciidocFormatterConfig.builder();
    transformations.applyTo(builder);
    tables.applyTo(builder, maxLineWidth);
    return builder.build();
  }

  private static int handleStdin(AsciidocFormatterConfig config, Diagnostics diagnostics) {
    try {
      new AsciidocFormatter(config).format(System.in, System.out);
    } catch (IOException e) {
      diagnostics.expectedError(
          ErrorMessages.format(ErrorMessages.STANDARD_INPUT, ErrorMessages.readFailure(e)), e);
      return 2;
    } catch (UnsupportedLineEndingException e) {
      diagnostics.expectedError(
          ErrorMessages.format(ErrorMessages.STANDARD_INPUT, ErrorMessages.MIXED_LINE_ENDINGS), e);
      return 2;
    }
    return 0;
  }
}
