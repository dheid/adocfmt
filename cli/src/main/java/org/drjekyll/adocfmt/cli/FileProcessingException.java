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

import java.util.Objects;

/**
 * Signals that a file could not be processed, carrying the file and the message to report as {@code
 * adocfmt: FILE: MESSAGE}.
 */
final class FileProcessingException extends Exception {

  private static final long serialVersionUID = 1L;

  private final String file;

  /**
   * @param file the file to name in the error message, as given or as found by the directory walk
   * @param message the message, starting with a lower-case letter and without a trailing period
   */
  FileProcessingException(String file, String message) {
    super(message);
    this.file = file;
  }

  /** Like the other constructor, keeping the failure that led to this one. */
  FileProcessingException(String file, String message, Throwable cause) {
    super(message, cause);
    this.file = file;
  }

  /** Returns the error line in the format {@code adocfmt: FILE: MESSAGE}. */
  String errorLine() {
    return ErrorMessages.format(file, Objects.requireNonNull(getMessage(), "message"));
  }
}
