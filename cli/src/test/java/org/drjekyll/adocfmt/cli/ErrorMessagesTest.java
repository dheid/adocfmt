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

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystemLoopException;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ErrorMessagesTest {

  @Test
  void formatsMessageWithFile() {
    assertThat(ErrorMessages.format("docs/a.adoc", "mixed line endings"))
        .isEqualTo("adocfmt: docs/a.adoc: mixed line endings");
  }

  @Test
  void formatsMessageWithoutFile() {
    assertThat(ErrorMessages.format("something failed")).isEqualTo("adocfmt: something failed");
  }

  @Test
  void keepsFileNamesWithSpacesUnquoted() {
    assertThat(ErrorMessages.format("my file.adoc", "mixed line endings"))
        .isEqualTo("adocfmt: my file.adoc: mixed line endings");
  }

  @Test
  void namesStandardInput() {
    assertThat(ErrorMessages.STANDARD_INPUT).isEqualTo("(standard input)");
  }

  @Test
  void reasonOfMissingFile() {
    assertThat(ErrorMessages.reason(new NoSuchFileException("x")))
        .isEqualTo("No such file or directory");
  }

  @Test
  void reasonOfAccessDenied() {
    assertThat(ErrorMessages.reason(new AccessDeniedException("x"))).isEqualTo("Permission denied");
  }

  @Test
  void reasonOfAccessDeniedIgnoresJdkReason() {
    assertThat(ErrorMessages.reason(new AccessDeniedException("x", null, "denied by policy")))
        .isEqualTo("Permission denied");
  }

  @Test
  void reasonOfNotADirectory() {
    assertThat(ErrorMessages.reason(new NotDirectoryException("x"))).isEqualTo("Not a directory");
  }

  @Test
  void reasonOfSymbolicLinkLoop() {
    assertThat(ErrorMessages.reason(new FileSystemLoopException("x")))
        .isEqualTo("Too many levels of symbolic links");
  }

  @Test
  void reasonOfFileSystemExceptionIsTheSystemReason() {
    assertThat(ErrorMessages.reason(new FileSystemException("x", null, "No space left on device")))
        .isEqualTo("No space left on device");
  }

  @Test
  void reasonOfFileSystemExceptionWithoutReasonNamesTheType() {
    assertThat(ErrorMessages.reason(new FileSystemException("x")))
        .isEqualTo("FileSystemException: x");
  }

  @Test
  void reasonOfOtherIoExceptionNamesTypeAndMessage() {
    assertThat(ErrorMessages.reason(new IOException("Stream closed")))
        .isEqualTo("IOException: Stream closed");
  }

  @Test
  void reasonOfIoExceptionWithoutMessageNamesTheType() {
    assertThat(ErrorMessages.reason(new IOException())).isEqualTo("IOException");
  }

  @Test
  void fileOfPrefersTheFileNamedByTheException() {
    assertThat(ErrorMessages.fileOf(new AccessDeniedException("d/locked"), Path.of("d")))
        .isEqualTo("d/locked");
  }

  @Test
  void fileOfFallsBackWithoutFileInTheException() {
    assertThat(ErrorMessages.fileOf(new IOException("boom"), Path.of("d"))).isEqualTo("d");
    assertThat(ErrorMessages.fileOf(new FileSystemException(null), Path.of("d"))).isEqualTo("d");
  }

  @Test
  void readFailureOfUndetectableCharset() {
    assertThat(ErrorMessages.readFailure(new UndetectableCharsetException()))
        .isEqualTo("cannot detect the character encoding");
  }

  @Test
  void readFailureOfUnsupportedCharset() {
    assertThat(ErrorMessages.readFailure(new UnsupportedEncodingException("Shift_JIS-2004")))
        .isEqualTo("unsupported character encoding Shift_JIS-2004");
  }

  @Test
  void readFailureOfSystemError() {
    assertThat(ErrorMessages.readFailure(new AccessDeniedException("x")))
        .isEqualTo("cannot read: Permission denied");
  }

  @Test
  void writeFailure() {
    assertThat(
            ErrorMessages.writeFailure(new FileSystemException("x", null, "Read-only file system")))
        .isEqualTo("cannot write: Read-only file system");
  }

  @Test
  void walkFailure() {
    assertThat(ErrorMessages.walkFailure(new AccessDeniedException("d/locked")))
        .isEqualTo("cannot read directory: Permission denied");
  }
}
