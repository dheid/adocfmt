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
import java.io.UnsupportedEncodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystemLoopException;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;

/**
 * Builds error messages in the GNU format for non-interactive programs: {@code adocfmt: FILE:
 * MESSAGE} or {@code adocfmt: MESSAGE}.
 *
 * <p>Messages start with a lower-case letter and have no trailing period. File names are not
 * quoted, so the {@code FILE:} part stays parsable. Errors caused by the operating system name the
 * failed operation and the system's reason, which is derived from the exception type because the
 * JDK leaves it out of {@link FileSystemException#getMessage()} for some types.
 */
final class ErrorMessages {

  /** The program name in every error message; constant, never derived from the jar or script. */
  static final String PROGRAM = "adocfmt";

  /** The name used for standard input in error messages. */
  static final String STANDARD_INPUT = "(standard input)";

  /** Reason for a file that does not exist. */
  static final String NO_SUCH_FILE = "No such file or directory";

  /** Reason for missing access rights. */
  static final String PERMISSION_DENIED = "Permission denied";

  /** Message for input that mixes line ending styles. */
  static final String MIXED_LINE_ENDINGS = "mixed line endings";

  /** Line that follows an internal error. */
  static final String REPORT_REQUEST =
      PROGRAM + ": please report this at https://github.com/dheid/adocfmt/issues";

  private static final Pattern LINE_BREAKS = Pattern.compile("\\R+");

  private ErrorMessages() {}

  /** Returns {@code adocfmt: internal error: TYPE: MESSAGE} on a single line. */
  static String internalError(Throwable failure) {
    String line = PROGRAM + ": internal error: " + failure.getClass().getSimpleName();
    String message = failure.getMessage();
    return message == null ? line : line + ": " + LINE_BREAKS.matcher(message).replaceAll(" ");
  }

  /** Returns the {@code adocfmt: hint: …} line for an expected error with an obvious fix. */
  static Optional<String> hint(Throwable cause) {
    String hint = null;
    if (cause instanceof UnsupportedLineEndingException) {
      hint = "convert all line endings to either LF or CRLF";
    } else if (cause instanceof UndetectableCharsetException) {
      hint = "only text files can be formatted; save the file as UTF-8";
    } else if (cause instanceof UnsupportedEncodingException) {
      hint = "save the file as UTF-8";
    }
    return Optional.ofNullable(hint).map(text -> PROGRAM + ": hint: " + text);
  }

  /** Returns {@code adocfmt: FILE: MESSAGE}. */
  static String format(String file, String message) {
    return PROGRAM + ": " + file + ": " + message;
  }

  /** Returns {@code adocfmt: MESSAGE}. */
  static String withoutFile(String message) {
    return PROGRAM + ": " + message;
  }

  /** Returns the reason for a failed operating-system operation. */
  static String reason(IOException e) {
    if (e instanceof NoSuchFileException) {
      return NO_SUCH_FILE;
    }
    if (e instanceof AccessDeniedException) {
      return PERMISSION_DENIED;
    }
    if (e instanceof NotDirectoryException) {
      return "Not a directory";
    }
    if (e instanceof FileSystemLoopException) {
      return "Too many levels of symbolic links";
    }
    if (e instanceof FileSystemException fileSystemException
        && fileSystemException.getReason() != null) {
      return fileSystemException.getReason();
    }
    String type = e.getClass().getSimpleName();
    return e.getMessage() == null ? type : type + ": " + e.getMessage();
  }

  /** Returns the file named by the exception, or {@code fallback} if it names none. */
  static String fileOf(IOException e, Path fallback) {
    if (e instanceof FileSystemException fileSystemException
        && fileSystemException.getFile() != null) {
      return fileSystemException.getFile();
    }
    return fallback.toString();
  }

  /** Returns the message for a failure while reading a file and detecting its encoding. */
  static String readFailure(IOException e) {
    if (e instanceof UndetectableCharsetException) {
      return "cannot detect the character encoding";
    }
    if (e instanceof UnsupportedEncodingException) {
      return "unsupported character encoding " + e.getMessage();
    }
    return "cannot read: " + reason(e);
  }

  /** Returns the message for a failure while writing a file. */
  static String writeFailure(IOException e) {
    return "cannot write: " + reason(e);
  }

  /** Returns the message for a failure while walking a directory. */
  static String walkFailure(IOException e) {
    return "cannot read directory: " + reason(e);
  }
}
