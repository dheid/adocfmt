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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import picocli.CommandLine;

class AsciidocFormatterCliTest {

  // Content that is already fully formatted (idempotent under all default options).
  // No trailing newline — the formatter strips trailing newlines via split(limit=0).
  private static final String FORMATTED = "== Title\n";

  // Content that needs the default --remove-trailing-header-equals transformation.
  private static final String UNFORMATTED = "== title ==\n";

  @TempDir private Path tempDir;

  private static String originalAnsi;

  // The tests compare plain text. Without this, picocli colors captured output where its heuristic
  // says so, for example on the Windows runner or with CLICOLOR_FORCE set.
  @BeforeAll
  static void disableColor() {
    originalAnsi = System.setProperty("picocli.ansi", "false");
  }

  @AfterAll
  static void restoreColor() {
    if (originalAnsi == null) {
      System.clearProperty("picocli.ansi");
    } else {
      System.setProperty("picocli.ansi", originalAnsi);
    }
  }

  // -------------------------------------------------------------------------
  // --check
  // -------------------------------------------------------------------------

  @Test
  void checkTogetherWithWriteIsAUsageErrorThatTouchesNoFile() throws Exception {
    Path file = writeFile("both.adoc", UNFORMATTED);

    String stderr = stderrOf("-c", "-w", file.toString());

    assertThat(List.of(stderr, Files.readString(file)))
        .satisfiesExactly(
            message -> assertThat(message).startsWith("adocfmt: ").contains("mutually exclusive"),
            content -> assertThat(content).isEqualTo(UNFORMATTED));
  }

  @Test
  void checkUnformattedFileReturnsExitCode1() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("--check", file.toString())).isEqualTo(1);
  }

  @Test
  void checkUnformattedFilePrintsDiff() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    ByteArrayOutputStream captured = captureStdout(() -> execute("--check", file.toString()));
    assertThat(captured.toString(StandardCharsets.UTF_8))
        .isEqualTo("Diff in " + file + " at line 1:\n-== title ==\n+== title\n");
  }

  @Test
  void undetectableCharsetIsReportedAsIoError() {
    assertThatThrownBy(() -> FileProcessor.toCharset(null))
        .isInstanceOf(UndetectableCharsetException.class)
        .isInstanceOf(IOException.class);
  }

  @Test
  void checkFormattedFilePrintsNothing() throws Exception {
    Path file = writeFile("test.adoc", FORMATTED);
    ByteArrayOutputStream captured = captureStdout(() -> execute("--check", file.toString()));
    assertThat(captured.toString(StandardCharsets.UTF_8)).isEmpty();
  }

  @Test
  void checkFormattedFileReturnsExitCode0() throws Exception {
    Path file = writeFile("test.adoc", FORMATTED);
    assertThat(execute("--check", file.toString())).isEqualTo(0);
  }

  @Test
  void checkShortAliasWorks() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("-c", file.toString())).isEqualTo(1);
  }

  @Test
  void checkMultipleFilesAllFormattedReturnsExitCode0() throws Exception {
    Path a = writeFile("a.adoc", FORMATTED);
    Path b = writeFile("b.adoc", "== Section\n");
    assertThat(execute("--check", a.toString(), b.toString())).isEqualTo(0);
  }

  @Test
  void checkMultipleFilesOneUnformattedReturnsExitCode1() throws Exception {
    Path a = writeFile("a.adoc", FORMATTED);
    Path b = writeFile("b.adoc", UNFORMATTED);
    assertThat(execute("--check", a.toString(), b.toString())).isEqualTo(1);
  }

  @Test
  void checkOnReadOnlyFileSucceeds() throws Exception {
    // Bug fix verification: writability check must not block --check
    Path file = writeFile("readonly.adoc", FORMATTED);
    assumeTrue(file.toFile().setWritable(false), "cannot make file read-only on this platform");
    try {
      assertThat(execute("--check", file.toString())).isEqualTo(0);
    } finally {
      file.toFile().setWritable(true);
    }
  }

  // -------------------------------------------------------------------------
  // --write
  // -------------------------------------------------------------------------

  @Test
  void writeFormatsFileInPlace() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("--write", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void writeWithTitleCaseFormatsHeading() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("--write", "--title-case", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(FORMATTED);
  }

  @Test
  void writeShortAliasWorks() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("-w", "-tc", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(FORMATTED);
  }

  @Test
  void writeAlreadyFormattedFileReturnsExitCode0AndLeavesFileUnchanged() throws Exception {
    Path file = writeFile("test.adoc", FORMATTED);
    assertThat(execute("--write", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(FORMATTED);
  }

  @Test
  void writeMultipleFilesFormatsAll() throws Exception {
    Path a = writeFile("a.adoc", UNFORMATTED);
    Path b = writeFile("b.adoc", "== section ==\n");
    assertThat(execute("--write", a.toString(), b.toString())).isEqualTo(0);
    assertThat(Files.readString(a, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(Files.readString(b, StandardCharsets.UTF_8)).isEqualTo("== section\n");
  }

  @Test
  void writeOnReadOnlyFileReturnsExitCode2() throws Exception {
    // Bug fix verification: writability check must apply when -w is used
    Path file = writeFile("readonly.adoc", UNFORMATTED);
    assumeTrue(file.toFile().setWritable(false), "cannot make file read-only on this platform");
    try {
      assertThat(execute("--write", file.toString())).isEqualTo(2);
    } finally {
      file.toFile().setWritable(true);
    }
  }

  @Test
  void writeOnReadOnlyFileReportsCannotWrite() throws Exception {
    Path file = writeFile("readonly.adoc", UNFORMATTED);
    assumeTrue(file.toFile().setWritable(false), "cannot make file read-only on this platform");
    assumeTrue(!Files.isWritable(file), "write permission is not enforced (e.g. running as root)");
    try {
      assertThat(stderrOf("--write", file.toString()))
          .isEqualTo(
              "adocfmt: " + file + ": cannot write: Permission denied" + System.lineSeparator());
    } finally {
      file.toFile().setWritable(true);
    }
  }

  @Test
  void writeAlreadyFormattedFileKeepsModificationTime() throws Exception {
    Path file = writeFile("test.adoc", FORMATTED);
    FileTime past = FileTime.from(Instant.parse("2020-01-01T00:00:00Z"));
    Files.setLastModifiedTime(file, past);

    assertThat(execute("--write", file.toString())).isZero();

    assertThat(Files.getLastModifiedTime(file)).isEqualTo(past);
  }

  @Test
  void writeThroughSymbolicLinkFormatsTargetAndKeepsLink() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("real"));
    Path target = writeFileIn(dir, "test.adoc", UNFORMATTED);
    Path link = AtomicFileWriterTest.createSymbolicLink(tempDir.resolve("link.adoc"), target);

    ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    captureStderr(stderr, () -> execute("--write", link.toString()));

    assertThat(Files.isSymbolicLink(link)).isTrue();
    assertThat(Files.readSymbolicLink(link)).isEqualTo(target);
    assertThat(Files.readString(target, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("Formatted " + link + System.lineSeparator());
  }

  @Test
  void writeIgnoresLeftoverTemporaryFileOfCrashedRun() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    Path leftover = writeFile(".test.adoc.123.tmp", "partial");

    assertThat(execute("--write", tempDir.toString())).isZero();

    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(Files.readString(leftover, StandardCharsets.UTF_8)).isEqualTo("partial");
  }

  @Test
  void writeInReadOnlyDirectoryFailsBeforeChangingAnyFile() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("readonly"));
    Path file = writeFileIn(dir, "test.adoc", UNFORMATTED);
    assumeTrue(dir.toFile().setWritable(false), "cannot make directory read-only on this platform");
    try {
      assumeTrue(!Files.isWritable(dir), "write permission is not enforced (e.g. running as root)");
      assertThat(stderrOf("--write", file.toString()))
          .isEqualTo(
              "adocfmt: "
                  + file
                  + ": cannot write: directory "
                  + dir.toRealPath()
                  + " is not writable (needed to replace the file atomically)"
                  + System.lineSeparator());
    } finally {
      dir.toFile().setWritable(true);
    }
  }

  @Test
  void writeThroughSymlinkNamesTheDirectoryOfTheTarget() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("readonly"));
    Path file = writeFileIn(dir, "test.adoc", UNFORMATTED);
    Path link = AtomicFileWriterTest.createSymbolicLink(tempDir.resolve("link.adoc"), file);
    assumeTrue(dir.toFile().setWritable(false), "cannot make directory read-only on this platform");
    try {
      assumeTrue(!Files.isWritable(dir), "write permission is not enforced (e.g. running as root)");
      assertThat(stderrOf("--write", link.toString()))
          .contains("directory " + dir.toRealPath() + " is not writable");
    } finally {
      dir.toFile().setWritable(true);
    }
  }

  @Test
  void checkInReadOnlyDirectoryStillReportsChanges() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("readonly"));
    Path file = writeFileIn(dir, "test.adoc", UNFORMATTED);
    assumeTrue(dir.toFile().setWritable(false), "cannot make directory read-only on this platform");
    try {
      assertThat(execute("--check", file.toString())).isEqualTo(1);
    } finally {
      dir.toFile().setWritable(true);
    }
  }

  @Test
  void writeFailureIsReportedForOperandAndKeepsOriginal() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    AtomicFileWriter failing =
        new AtomicFileWriter((temp, target) -> {
          throw new FileSystemException(temp.toString(), null, "No space left on device");
        });
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    int exitCode =
        captureStderr(
            stderr,
            () ->
                new CommandLine(
                        new AsciidocFormatterCli(failing, ConfigurationLocations.ofThisProcess()))
                    .execute("--write", file.toString()));

    assertThat(exitCode).isEqualTo(2);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": cannot write: No space left on device"
                + System.lineSeparator());
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(UNFORMATTED);
    try (Stream<Path> files = Files.list(tempDir)) {
      assertThat(files).containsExactly(file);
    }
  }

  // -------------------------------------------------------------------------
  // No flags — print-to-stdout mode
  // -------------------------------------------------------------------------

  @Test
  void noFlagsFormattedFileReturnsExitCode0() throws Exception {
    Path file = writeFile("test.adoc", FORMATTED);
    assertThat(execute(file.toString())).isEqualTo(0);
  }

  @Test
  void noFlagsSingleUnformattedFilePrintsFormattedContentToStdout() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    ByteArrayOutputStream captured = captureStdout(() -> execute(file.toString()));
    assertThat(captured.toString(StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void noFlagsMultipleFilesOneChangedPrintsWarningToStderr() throws Exception {
    Path a = writeFile("a.adoc", FORMATTED);
    Path b = writeFile("b.adoc", UNFORMATTED);
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    captureStderr(stderr, () -> execute(a.toString(), b.toString()));
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("Would format " + b + " (use -w to write)" + System.lineSeparator());
  }

  @Test
  void noFlagsMultipleFilesOneChangedPrintsNothingToStdout() throws Exception {
    Path a = writeFile("a.adoc", FORMATTED);
    Path b = writeFile("b.adoc", UNFORMATTED);
    ByteArrayOutputStream stdout = captureStdout(() -> execute(a.toString(), b.toString()));
    assertThat(stdout.toString(StandardCharsets.UTF_8)).isEmpty();
  }

  @Test
  void writePrintsStatusLineToStderr() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    captureStderr(stderr, () -> execute("--write", file.toString()));
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo("Formatted " + file + System.lineSeparator());
  }

  @Test
  void writePrintsNothingToStdout() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    ByteArrayOutputStream stdout = captureStdout(() -> execute("--write", file.toString()));
    assertThat(stdout.toString(StandardCharsets.UTF_8)).isEmpty();
  }

  @Test
  void noFlagsMultipleFilesNoneChangedReturnsExitCode0() throws Exception {
    Path a = writeFile("a.adoc", FORMATTED);
    Path b = writeFile("b.adoc", "== Section");
    assertThat(execute(a.toString(), b.toString())).isEqualTo(0);
  }

  // -------------------------------------------------------------------------
  // Error cases — exit code 2
  // -------------------------------------------------------------------------

  @Test
  void binaryFileIsRejected() throws Exception {
    Path file = tempDir.resolve("image.adoc");
    Files.write(
        file, new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0x0D});

    assertThat(stderrOf(file.toString()))
        .startsWith(
            "adocfmt: " + file + ": cannot detect the character encoding" + System.lineSeparator());
  }

  @Test
  void binaryFileIsNotWritten() throws Exception {
    Path file = tempDir.resolve("data.adoc");
    byte[] binary = {'=', '=', ' ', 't', 0, 0, 'x', ' ', '=', '=', '\n'};
    Files.write(file, binary);

    stderrOf("--write", file.toString());

    assertThat(file).hasBinaryContent(binary);
  }

  @ParameterizedTest
  @CsvSource({
    "UTF-8, '== Title\n\nGrößere Äpfel für 5 € – „Anführung“.\n'",
    "UTF-16, '== Title\n\nGrößere Äpfel für 5 € – „Anführung“.\n'",
    "ISO-8859-1, '== Title\n\nGrößere Äpfel, Öl und Übermaß, ça va, señor.\n'",
    "windows-1252, '== Title\n\nGrößere Äpfel für 5 € – „Anführung“ und Übermaß.\n'"
  })
  void textInSupportedEncodingIsAccepted(String charset, String text) throws Exception {
    Path file = tempDir.resolve("text.adoc");
    Files.write(file, text.replace("\\n", "\n").getBytes(Charset.forName(charset)));

    assertThat(execute("--check", file.toString())).isZero();
  }

  @Test
  void nonExistentFileReturnsExitCode2() {
    Path missing = tempDir.resolve("missing.adoc");
    assertThat(execute(missing.toString())).isEqualTo(2);
  }

  @Test
  void nonExistentFileIsReportedInGnuFormat() {
    Path missing = tempDir.resolve("missing.adoc");
    assertThat(stderrOf(missing.toString()))
        .isEqualTo("adocfmt: " + missing + ": No such file or directory" + System.lineSeparator());
  }

  @Test
  void nonExistentDirectoryIsReportedInGnuFormat() {
    Path missing = tempDir.resolve("nodir");
    assertThat(stderrOf("--check", missing.toString()))
        .isEqualTo("adocfmt: " + missing + ": No such file or directory" + System.lineSeparator());
  }

  @Test
  void unreadableFileIsReportedWithReason() throws Exception {
    Path file = writeFile("noread.adoc", UNFORMATTED);
    assumeTrue(file.toFile().setReadable(false), "cannot remove read permission");
    assumeTrue(!Files.isReadable(file), "read permission is not enforced (e.g. running as root)");
    try {
      assertThat(stderrOf(file.toString()))
          .isEqualTo(
              "adocfmt: " + file + ": cannot read: Permission denied" + System.lineSeparator());
    } finally {
      file.toFile().setReadable(true);
    }
  }

  @Test
  void mixedLineEndingsInFileAreReportedInGnuFormat() throws Exception {
    Path file = writeFile("mixed.adoc", "line1\nline2\r\nline3");
    assertThat(stderrOf("--check", file.toString()))
        .isEqualTo(
            "adocfmt: "
                + file
                + ": mixed line endings"
                + System.lineSeparator()
                + "adocfmt: hint: convert all line endings to either LF or CRLF"
                + System.lineSeparator());
  }

  @Test
  void mixedLineEndingsOnStdinAreReportedForStandardInput() {
    InputStream originalIn = System.in;
    try {
      System.setIn(new ByteArrayInputStream("a\nb\r\n".getBytes(StandardCharsets.UTF_8)));
      assertThat(stderrOf())
          .isEqualTo(
              "adocfmt: (standard input): mixed line endings"
                  + System.lineSeparator()
                  + "adocfmt: hint: convert all line endings to either LF or CRLF"
                  + System.lineSeparator());
    } finally {
      System.setIn(originalIn);
    }
  }

  @Test
  void unreadableStandardInputIsReportedForStandardInput() {
    InputStream originalIn = System.in;
    try {
      System.setIn(
          new InputStream() {
            @Override
            public int read() throws IOException {
              throw new IOException("closed");
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
              throw new IOException("closed");
            }
          });
      assertThat(stderrOf()).startsWith("adocfmt: (standard input): ");
    } finally {
      System.setIn(originalIn);
    }
  }

  @Test
  void emptyDirectoryReturnsExitCode0() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("emptydir"));
    assertThat(execute(dir.toString())).isEqualTo(0);
  }

  @Test
  void mixedLineEndingsReturnsExitCode2() throws Exception {
    Path file = writeFile("mixed.adoc", "line1\nline2\r\nline3");
    assertThat(execute("--check", file.toString())).isEqualTo(2);
  }

  @Test
  void invalidFileDoesNotStopCheckOfTheOtherFiles() throws Exception {
    Path missing = tempDir.resolve("missing.adoc");
    Path unformatted = writeFile("unformatted.adoc", UNFORMATTED);
    ByteArrayOutputStream stdout =
        captureStdout(() ->
            assertThat(execute("--check", missing.toString(), unformatted.toString()))
                .isEqualTo(2));
    assertThat(stdout.toString(StandardCharsets.UTF_8)).contains("unformatted.adoc");
  }

  @Test
  void everyInvalidFileIsReportedOnce() throws Exception {
    Path first = tempDir.resolve("first.adoc");
    Path second = tempDir.resolve("second.adoc");
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    int exitCode =
        captureStderr(stderr, () -> execute("--check", first.toString(), second.toString()));
    assertThat(exitCode).isEqualTo(2);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .isEqualTo(
            "adocfmt: "
                + first
                + ": No such file or directory"
                + System.lineSeparator()
                + "adocfmt: "
                + second
                + ": No such file or directory"
                + System.lineSeparator());
  }

  @Test
  void writeWithInvalidFileWritesNoFile() throws Exception {
    Path missing = tempDir.resolve("missing.adoc");
    Path unformatted = writeFile("unformatted.adoc", UNFORMATTED);
    assertThat(execute("-w", missing.toString(), unformatted.toString())).isEqualTo(2);
    assertThat(Files.readString(unformatted)).isEqualTo(UNFORMATTED);
  }

  @Test
  void missingOperandDoesNotHideTheOtherOperandsOfADirectoryWalk() throws Exception {
    Path missing = tempDir.resolve("missing.adoc");
    Path dir = Files.createDirectory(tempDir.resolve("docs"));
    writeFileIn(dir, "a.adoc", UNFORMATTED);
    ByteArrayOutputStream stdout =
        captureStdout(
            () -> assertThat(execute("--check", missing.toString(), dir.toString())).isEqualTo(2));
    assertThat(stdout.toString(StandardCharsets.UTF_8)).contains("a.adoc");
  }

  @Test
  void unreadableSubdirectoryReturnsExitCode2WithoutStackTrace() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("walked"));
    writeFileIn(dir, "a.adoc", FORMATTED);
    Path locked = Files.createDirectory(dir.resolve("locked"));
    assumeTrue(locked.toFile().setReadable(false), "cannot remove read permission");
    assumeTrue(!Files.isReadable(locked), "read permission is not enforced (e.g. running as root)");
    try {
      ByteArrayOutputStream stderr = new ByteArrayOutputStream();
      ByteArrayOutputStream stdout =
          captureStdout(() -> {
            int exitCode = captureStderr(stderr, () -> execute("--check", dir.toString()));
            assertThat(exitCode).isEqualTo(2);
          });
      assertThat(stdout.toString(StandardCharsets.UTF_8)).isEmpty();
      assertThat(stderr.toString(StandardCharsets.UTF_8))
          .isEqualTo(
              "adocfmt: "
                  + locked
                  + ": cannot read directory: Permission denied"
                  + System.lineSeparator());
    } finally {
      locked.toFile().setReadable(true);
    }
  }

  @Test
  void unexpectedExceptionReturnsExitCode2() {
    AsciidocFormatterCli failing =
        new AsciidocFormatterCli() {
          @Override
          public Integer call() {
            throw new IllegalStateException("boom");
          }
        };
    int exitCode =
        captureStderr(
            new ByteArrayOutputStream(), () -> new CommandLine(failing).execute("--check"));
    assertThat(exitCode).isEqualTo(2);
  }

  @Test
  void errorReturnsExitCode2() {
    AsciidocFormatterCli failing =
        new AsciidocFormatterCli() {
          @Override
          public Integer call() {
            throw new StackOverflowError("deep");
          }
        };
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    int exitCode = captureStderr(stderr, () -> AsciidocFormatterCli.run(failing, "--check"));
    assertThat(exitCode).isEqualTo(2);
    assertThat(stderr.toString(StandardCharsets.UTF_8))
        .contains("internal error: StackOverflowError: deep");
  }

  @Test
  void runReturnsExitCodeOfCommand() throws Exception {
    Path file = writeFile("test.adoc", UNFORMATTED);
    captureStdout(() ->
        assertThat(AsciidocFormatterCli.run(new AsciidocFormatterCli(), "--check", file.toString()))
            .isEqualTo(1));
  }

  // -------------------------------------------------------------------------
  // Directory traversal
  // -------------------------------------------------------------------------

  @Test
  void writeDirectoryRecursesIntoSubdirectoriesAtMultipleDepths() throws Exception {
    Path sub = Files.createDirectories(tempDir.resolve("sub"));
    Path deep = Files.createDirectories(sub.resolve("deep"));
    Path a = writeFileIn(sub, "a.adoc", UNFORMATTED);
    Path b = writeFileIn(deep, "b.adoc", UNFORMATTED);
    assertThat(execute("--write", tempDir.toString())).isEqualTo(0);
    assertThat(Files.readString(a, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(Files.readString(b, StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void checkDirectoryDetectsUnformattedFilesInSubdirectory() throws Exception {
    Path sub = Files.createDirectories(tempDir.resolve("sub"));
    writeFileIn(sub, "nested.adoc", UNFORMATTED);
    assertThat(execute("--check", tempDir.toString())).isEqualTo(1);
  }

  @Test
  void checkDirectoryProcessesAllFilesAndReportsBoth() throws Exception {
    Path sub = Files.createDirectories(tempDir.resolve("sub"));
    writeFileIn(sub, "a.adoc", UNFORMATTED);
    writeFileIn(sub, "b.adoc", UNFORMATTED);
    ByteArrayOutputStream captured = captureStdout(() -> execute("--check", tempDir.toString()));
    String output = captured.toString(StandardCharsets.UTF_8);
    assertThat(output).contains("a.adoc");
    assertThat(output).contains("b.adoc");
    assertThat(execute("--check", tempDir.toString())).isEqualTo(1);
  }

  @Test
  void directoryRecursionExcludesAscExtension() throws Exception {
    writeFile("matching.adoc", FORMATTED);
    writeFile("also.asciidoc", FORMATTED);
    writeFile("ignored.asc", UNFORMATTED);
    assertThat(execute("--check", tempDir.toString())).isEqualTo(0);
  }

  @Test
  void directoryRecursionIncludesAdocAndAsciidocExtensions() throws Exception {
    Path a = writeFile("doc.adoc", UNFORMATTED);
    Path b = writeFile("guide.asciidoc", UNFORMATTED);
    assertThat(execute("--write", tempDir.toString())).isEqualTo(0);
    assertThat(Files.readString(a, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(Files.readString(b, StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void explicitAscFileIsProcessedRegardlessOfExtension() throws Exception {
    Path file = writeFile("doc.asc", UNFORMATTED);
    assertThat(execute("--write", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void explicitAscFileIsDetectedByCheckMode() throws Exception {
    Path file = writeFile("doc.asc", UNFORMATTED);
    assertThat(execute("--check", file.toString())).isEqualTo(1);
  }

  @Test
  void mixedFileAndDirectoryArgumentsAreHandled() throws Exception {
    Path dir = Files.createDirectories(tempDir.resolve("docs"));
    Path inDir = writeFileIn(dir, "in.adoc", UNFORMATTED);
    Path explicit = writeFile("explicit.adoc", UNFORMATTED);
    assertThat(execute("--write", dir.toString(), explicit.toString())).isEqualTo(0);
    assertThat(Files.readString(inDir, StandardCharsets.UTF_8)).isEqualTo("== title\n");
    assertThat(Files.readString(explicit, StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  @Test
  void directoryFilesAreProcessedInSortedOrder() throws Exception {
    writeFile("b.adoc", UNFORMATTED);
    writeFile("a.adoc", UNFORMATTED);
    ByteArrayOutputStream captured = captureStdout(() -> execute("--check", tempDir.toString()));
    String output = captured.toString(StandardCharsets.UTF_8);
    assertThat(output.indexOf("a.adoc")).isLessThan(output.indexOf("b.adoc"));
  }

  // -------------------------------------------------------------------------
  // Stdin
  // -------------------------------------------------------------------------

  @Test
  void noFileArgumentsReadFromStdinAndWriteFormattedOutputToStdout() throws Exception {
    byte[] input = UNFORMATTED.getBytes(StandardCharsets.UTF_8);
    InputStream originalIn = System.in;
    ByteArrayOutputStream captured = new ByteArrayOutputStream();
    PrintStream originalOut = System.out;
    try {
      System.setIn(new ByteArrayInputStream(input));
      System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
      assertThat(new CommandLine(new AsciidocFormatterCli()).execute()).isEqualTo(0);
    } finally {
      System.setIn(originalIn);
      System.setOut(originalOut);
    }
    assertThat(captured.toString(StandardCharsets.UTF_8)).isEqualTo("== title\n");
  }

  // -------------------------------------------------------------------------
  // Option flags
  // -------------------------------------------------------------------------

  @Test
  void disableDefaultOptionPreservesContent() throws Exception {
    // --remove-trailing-header-equals is on by default; disabling it leaves "==" intact
    Path file = writeFile("test.adoc", UNFORMATTED);
    assertThat(execute("--check", "--remove-trailing-header-equals=false", file.toString()))
        .isEqualTo(0);
  }

  @Test
  void enableNonDefaultOptionTransformsContent() throws Exception {
    Path file = writeFile("test.adoc", "== the title\n");
    assertThat(execute("--write", "--title-case", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("== The Title\n");
  }

  @Test
  void enableNonDefaultOptionWithShortAlias() throws Exception {
    Path file = writeFile("test.adoc", "- item\n");
    assertThat(execute("--write", "-nlb", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("* item\n");
  }

  @Test
  void enableNonDefaultOptionWithLongAlias() throws Exception {
    Path file = writeFile("test.adoc", "- item\n");
    assertThat(execute("--write", "--normalize-list-bullets", file.toString())).isEqualTo(0);
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("* item\n");
  }

  @Test
  void listBulletWithAttachedValueSelectsHyphen() throws Exception {
    Path file = writeFile("test.adoc", "* item\n");
    execute("--write", "--normalize-list-bullets", "--list-bullet=HYPHEN", file.toString());
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("- item\n");
  }

  @Test
  void listBulletWithSeparateValueSelectsHyphen() throws Exception {
    Path file = writeFile("test.adoc", "* item\n");
    execute("--write", "--normalize-list-bullets", "--list-bullet", "HYPHEN", file.toString());
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("- item\n");
  }

  @Test
  void listBulletAloneLeavesBulletsUnchanged() throws Exception {
    Path file = writeFile("test.adoc", "* item\n");
    execute("--write", "--list-bullet=HYPHEN", file.toString());
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo("* item\n");
  }

  // -------------------------------------------------------------------------
  // Helpers
  // -------------------------------------------------------------------------

  @Test
  void tableMaxLineWidthBelowMinimumIsRejected() throws Exception {
    Path file = writeFile("a.adoc", "text   \n");

    for (String value : new String[] {"0", "-5", "-99999999999"}) {
      assertThat(stderrOf("--write", "--table-max-line-width=" + value, file.toString()))
          .isEqualTo(
              "adocfmt: --table-max-line-width: value "
                  + value
                  + " is out of range (minimum 1)"
                  + System.lineSeparator());
    }

    assertThat(Files.readString(file)).isEqualTo("text   \n");
  }

  @Test
  void tooLargeTableMaxLineWidthIsReportedAsOutOfRange() {
    assertThat(stderrOf("-tmlw=99999999999", "--format-tables=false"))
        .isEqualTo(
            "adocfmt: --table-max-line-width: value 99999999999 is out of range (maximum 2147483647)"
                + System.lineSeparator());
  }

  @Test
  void nonNumericTableMaxLineWidthIsAUsageError() {
    assertThat(stderrOf("--table-max-line-width=abc"))
        .startsWith(
            "adocfmt: invalid value for option '--table-max-line-width': 'abc' is not an int")
        .contains("Try 'adocfmt --help' for more information.");
  }

  @Test
  void smallestAndLargestTableMaxLineWidthAreAccepted() throws Exception {
    Path file = writeFile("a.adoc", "text\n");

    assertThat(execute("--check", "-tmlw=1", file.toString())).isZero();
    assertThat(execute("--check", "-tmlw=2147483647", file.toString())).isZero();
  }

  private Path writeFile(String name, String content) throws IOException {
    Path file = tempDir.resolve(name);
    Files.writeString(file, content, StandardCharsets.UTF_8);
    return file;
  }

  private static Path writeFileIn(Path dir, String name, String content) throws IOException {
    Path file = dir.resolve(name);
    Files.writeString(file, content, StandardCharsets.UTF_8);
    return file;
  }

  private static int execute(String... args) {
    return AsciidocFormatterCli.run(new AsciidocFormatterCli(), args);
  }

  /**
   * Runs the CLI, asserts exit status 2 and empty stdout, and returns what it printed to stderr.
   */
  private static String stderrOf(String... args) {
    ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    ByteArrayOutputStream stdout =
        captureStdout(() -> assertThat(captureStderr(stderr, () -> execute(args))).isEqualTo(2));
    assertThat(stdout.toString(StandardCharsets.UTF_8)).isEmpty();
    return stderr.toString(StandardCharsets.UTF_8);
  }

  private static int captureStderr(ByteArrayOutputStream target, IntSupplier action) {
    PrintStream original = System.err;
    System.setErr(new PrintStream(target, true, StandardCharsets.UTF_8));
    try {
      return action.getAsInt();
    } finally {
      System.setErr(original);
    }
  }

  private static ByteArrayOutputStream captureStdout(Runnable action) {
    PrintStream original = System.out;
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    System.setOut(new PrintStream(baos, true, StandardCharsets.UTF_8));
    try {
      action.run();
    } finally {
      System.setOut(original);
    }
    return baos;
  }
}
