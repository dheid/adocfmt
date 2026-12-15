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
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import org.drjekyll.adocfmt.AsciidocFormatter;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.drjekyll.adocfmt.UnsupportedLineEndingException;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;

/** Formats one file and writes, compares or prints the result, depending on the mode. */
@RequiredArgsConstructor
final class FileProcessor {

  private final AsciidocFormatterConfig config;
  private final boolean check;
  private final boolean write;
  private final AtomicFileWriter fileWriter;
  private final Diagnostics diagnostics;

  /**
   * Formats {@code file}.
   *
   * @param file the file to format
   * @param totalFiles the number of files of this run
   * @return whether formatting changes the file
   * @throws FileProcessingException if the file cannot be read, formatted or written
   */
  boolean process(Path file, int totalFiles) throws FileProcessingException {
    return apply(prepare(file), totalFiles);
  }

  /**
   * Reads and formats {@code file} without changing anything, so that every problem of a run can be
   * found before the first file is written.
   *
   * @param file the file to format
   * @return the formatted file
   * @throws FileProcessingException if the file cannot be read or formatted, or, with {@code
   *     --write}, not be written
   */
  PreparedFile prepare(Path file) throws FileProcessingException {
    checkAccess(file);
    byte[] original;
    Charset charset;
    String originalText;
    try {
      original = Files.readAllBytes(file);
      charset = toCharset(new CharsetDetector().setText(original).detect());
      diagnostics.detectedCharset(file, charset);
      originalText = TextDecoder.decode(original, charset);
    } catch (IOException e) {
      throw new FileProcessingException(
          ErrorMessages.fileOf(e, file), ErrorMessages.readFailure(e), e);
    }
    String formattedText;
    try {
      formattedText = new AsciidocFormatter(config).format(originalText);
    } catch (UnsupportedLineEndingException e) {
      throw new FileProcessingException(file.toString(), ErrorMessages.MIXED_LINE_ENDINGS, e);
    }
    boolean changed = !Arrays.equals(original, formattedText.getBytes(charset));
    return new PreparedFile(file, charset, originalText, formattedText, changed);
  }

  /**
   * Writes, compares or prints a prepared file, depending on the mode.
   *
   * @param prepared the file returned by {@link #prepare(Path)}
   * @param totalFiles the number of files of this run
   * @return whether formatting changes the file
   * @throws FileProcessingException if the file cannot be written
   */
  boolean apply(PreparedFile prepared, int totalFiles) throws FileProcessingException {
    if (!prepared.changed()) {
      return false;
    }
    Path file = prepared.file();
    byte[] formatted = prepared.formattedText().getBytes(prepared.charset());
    if (write) {
      writeBack(file, formatted);
    } else if (check) {
      System.out.print(
          new DiffRenderer(CommandLine.Help.Ansi.AUTO.enabled())
              .render(file.toString(), prepared.originalText(), prepared.formattedText()));
    } else {
      preview(file, formatted, totalFiles);
    }
    return true;
  }

  private void writeBack(Path file, byte[] formatted) throws FileProcessingException {
    try {
      fileWriter.write(file, formatted);
    } catch (IOException e) {
      // Names the operand, not the temporary file the exception may refer to.
      throw new FileProcessingException(file.toString(), ErrorMessages.writeFailure(e), e);
    }
    System.err.println("Formatted " + file);
  }

  private static void preview(Path file, byte[] formatted, int totalFiles) {
    if (totalFiles == 1) {
      System.out.write(formatted, 0, formatted.length);
    } else {
      System.err.println("Would format " + file + " (use -w to write)");
    }
  }

  private void checkAccess(Path file) throws FileProcessingException {
    if (!Files.exists(file)) {
      throw new FileProcessingException(file.toString(), ErrorMessages.NO_SUCH_FILE);
    }
    if (!Files.isReadable(file)) {
      throw new FileProcessingException(
          file.toString(), "cannot read: " + ErrorMessages.PERMISSION_DENIED);
    }
    if (write) {
      checkWriteAccess(file);
    }
  }

  /** Checks the file and the directory {@link AtomicFileWriter} creates its temporary file in. */
  private static void checkWriteAccess(Path file) throws FileProcessingException {
    if (!Files.isWritable(file)) {
      throw new FileProcessingException(
          file.toString(), "cannot write: " + ErrorMessages.PERMISSION_DENIED);
    }
    try {
      Path directory = AtomicFileWriter.targetDirectory(file);
      if (!Files.isWritable(directory)) {
        throw new FileProcessingException(
            file.toString(),
            "cannot write: directory "
                + directory
                + " is not writable (needed to replace the file atomically)");
      }
    } catch (IOException e) {
      throw new FileProcessingException(file.toString(), ErrorMessages.writeFailure(e), e);
    }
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
}
