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

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.drjekyll.adocfmt.AsciidocFormatterConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileProcessorTest {

  @TempDir private Path tempDir;

  @Test
  void reportsAFailureToReadTheFile() {
    FileProcessor processor = processor(new AtomicFileWriter());

    // A directory passes the access checks but cannot be read as a file.
    assertThatThrownBy(() -> processor.process(tempDir, 1))
        .isInstanceOf(FileProcessingException.class)
        .hasCauseInstanceOf(IOException.class);
  }

  @Test
  void reportsAFailureToWriteTheFile() throws IOException {
    Path file = Files.writeString(tempDir.resolve("test.adoc"), "== Title", StandardCharsets.UTF_8);
    FileProcessor processor =
        processor(
            new AtomicFileWriter((temp, target) -> {
              throw new IOException("disk full");
            }));

    assertThatThrownBy(() -> processor.process(file, 1))
        .isInstanceOf(FileProcessingException.class)
        .hasRootCauseMessage("disk full");
  }

  private static FileProcessor processor(AtomicFileWriter writer) {
    AsciidocFormatterConfig config = AsciidocFormatterConfig.builder().build();
    return new FileProcessor(
        config, /* check= */ false, /* write= */ true, writer, new Diagnostics(/* debug= */ false));
  }
}
