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
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;
import picocli.CommandLine;
import picocli.CommandLine.ArgGroup;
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
    customSynopsis = "adocfmt [OPTION]... [FILE]...",
    sortOptions = false,
    exitCodeListHeading = "%nExit status:%n",
    exitCodeList = {
      "0:Success.",
      "1:--check found files that would change.",
      "2:Error: usage, file access, I/O or internal error."
    },
    footer = {
      "",
      "Examples:",
      "  adocfmt --write README.adoc       Format a file in place.",
      "  adocfmt --check docs              Check all AsciiDoc files below docs.",
      "  adocfmt < in.adoc > out.adoc      Format stdin to stdout.",
      "",
      "Configuration files set formatting options as 'title-case = true' lines.",
      "The command line overrides them, and each file overrides those below it:",
      "  .adocfmt.properties in the working directory or its nearest parent",
      "  $XDG_CONFIG_HOME/adocfmt/adocfmt.properties (default ~/.config)",
      "  adocfmt/adocfmt.properties in $XDG_CONFIG_DIRS (default /etc/xdg)",
      "",
      "Report bugs to: https://github.com/dheid/adocfmt/issues",
      "adocfmt home page: <https://github.com/dheid/adocfmt>"
    },
    versionProvider = VersionProvider.class,
    description = "An opinionated AsciiDoc formatter.",
    exitCodeOnExecutionException = 2)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class AsciidocFormatterCli implements Callable<Integer> {

  @ArgGroup(exclusive = true)
  private final ModeOptions mode = new ModeOptions();

  @ArgGroup(exclusive = true)
  private final ConfigurationOptions configuration = new ConfigurationOptions();

  @Option(
      names = {"-d", "--debug"},
      order = 21,
      description = "Print stack traces and diagnostic details to stderr.")
  private boolean debug;

  @Mixin private final TransformationOptions transformations = new TransformationOptions();

  @Mixin private final TableOptions tables = new TableOptions();

  @Getter(AccessLevel.PACKAGE)
  @Option(
      names = {"-h", "--help"},
      usageHelp = true,
      order = 22,
      description = "Show this help message and exit.")
  private boolean helpRequested;

  @Getter(AccessLevel.PACKAGE)
  @Option(
      names = {"-V", "--version"},
      versionHelp = true,
      order = 23,
      description = "Print version information and exit.")
  private boolean versionRequested;

  @Spec private CommandSpec spec;

  @Parameters(
      paramLabel = "[FILE]...",
      hideParamSyntax = true,
      description =
          "Files and directories to format. Directories are searched for .adoc and .asciidoc files;"
              + " symbolic links found there are not followed. If empty, read from stdin.")
  private List<Path> files = new ArrayList<>();

  private final AtomicFileWriter fileWriter;

  private final ConfigurationLocations locations;

  /** Creates the command with the atomic file writer used for {@code --write}. */
  public AsciidocFormatterCli() {
    this(new AtomicFileWriter(), ConfigurationLocations.ofThisProcess());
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
    Diagnostics diagnostics = new Diagnostics(debug);
    try {
      new ConfiguredOptions(spec, diagnostics).apply(configuration.files(locations));
    } catch (FileProcessingException e) {
      return report(List.of(e), diagnostics);
    }
    int maxLineWidth = tables.parseMaxLineWidth(spec.commandLine());
    if (maxLineWidth < 1) {
      return 2;
    }
    AsciidocFormatterConfig config = createConfig(maxLineWidth);

    if (files.isEmpty()) {
      return handleStdin(config, diagnostics);
    }

    return processFiles(config, diagnostics);
  }

  private int processFiles(AsciidocFormatterConfig config, Diagnostics diagnostics) {
    List<FileProcessingException> failures = new ArrayList<>();
    List<Path> resolvedFiles = AsciidocFiles.expand(files, failures);
    FileProcessor processor =
        new FileProcessor(config, mode.isCheck(), mode.isWrite(), fileWriter, diagnostics);
    List<PreparedFile> prepared = new ArrayList<>();
    for (Path file : resolvedFiles) {
      try {
        prepared.add(processor.prepare(file));
      } catch (FileProcessingException e) {
        failures.add(e);
      }
    }
    // Nothing is written unless every operand is valid (CLI-ROB-1).
    if (mode.isWrite() && !failures.isEmpty()) {
      return report(failures, diagnostics);
    }

    boolean anyChanged = applyAll(processor, prepared, resolvedFiles.size(), failures);
    if (!failures.isEmpty()) {
      return report(failures, diagnostics);
    }
    return mode.isCheck() && anyChanged ? 1 : 0;
  }

  private static boolean applyAll(
      FileProcessor processor,
      List<PreparedFile> prepared,
      int totalFiles,
      List<FileProcessingException> failures) {
    boolean anyChanged = false;
    for (PreparedFile file : prepared) {
      try {
        anyChanged |= processor.apply(file, totalFiles);
      } catch (FileProcessingException e) {
        failures.add(e);
      }
    }
    return anyChanged;
  }

  private static int report(List<FileProcessingException> failures, Diagnostics diagnostics) {
    for (FileProcessingException failure : failures) {
      diagnostics.expectedError(failure.errorLine(), failure.getCause());
    }
    return 2;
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
