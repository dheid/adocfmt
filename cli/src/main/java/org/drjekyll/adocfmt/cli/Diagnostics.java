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

import java.nio.charset.Charset;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Writes errors and, with {@code --debug}, diagnostic details to stderr. Stack traces and {@code
 * debug:} lines are never printed without {@code --debug}.
 */
@RequiredArgsConstructor
final class Diagnostics {

  private final boolean debug;

  /** Reports an expected error, followed by a hint if the fix is obvious. */
  void expectedError(String errorLine, @Nullable Throwable cause) {
    System.err.println(errorLine);
    if (cause != null) {
      ErrorMessages.hint(cause).ifPresent(System.err::println);
      printStackTrace(cause);
    }
  }

  /** Reports a failure that is a bug in adocfmt and asks for a bug report. */
  void internalError(Throwable failure) {
    System.err.println(ErrorMessages.internalError(failure));
    System.err.println(ErrorMessages.REPORT_REQUEST);
    printStackTrace(failure);
  }

  /** Reports the charset detected for {@code file}. */
  void detectedCharset(Path file, Charset charset) {
    if (debug) {
      System.err.println(
          ErrorMessages.format("debug: " + file, "detected charset " + charset.name()));
    }
  }

  /** Reports a configuration file that was read. */
  void readConfiguration(Path file) {
    if (debug) {
      System.err.println(ErrorMessages.format("debug: " + file, "read configuration"));
    }
  }

  /** Reports that no configuration file was read. */
  void noConfiguration() {
    if (debug) {
      System.err.println(ErrorMessages.withoutFile("debug: no configuration file"));
    }
  }

  private void printStackTrace(Throwable failure) {
    if (debug) {
      failure.printStackTrace(System.err);
    }
  }
}
