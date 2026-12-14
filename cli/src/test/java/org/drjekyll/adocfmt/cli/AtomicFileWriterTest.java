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
import static org.junit.jupiter.api.Assumptions.abort;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AtomicFileWriterTest {

  private static final byte[] OLD = "old content\n".getBytes(StandardCharsets.UTF_8);

  private static final byte[] NEW = "new content\n".getBytes(StandardCharsets.UTF_8);

  @TempDir private Path tempDir;

  @Test
  void replacesContent() throws Exception {
    Path file = write("doc.adoc");

    new AtomicFileWriter().write(file, NEW);

    assertThat(file).hasBinaryContent(NEW);
    assertThat(filesIn(tempDir)).containsExactly(file);
  }

  @ParameterizedTest
  @ValueSource(strings = {"rw-r-----", "rwxr-xr-x", "rw-rw-rw-"})
  void keepsPosixPermissions(String permissions) throws Exception {
    assumeTrue(isPosix(), "no POSIX permissions on this file system");
    Path file = write("doc.adoc");
    Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(permissions));

    new AtomicFileWriter().write(file, NEW);

    assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        .isEqualTo(permissions);
  }

  @Test
  void replacesTargetOfSymbolicLinkAndKeepsLink() throws Exception {
    Path dir = Files.createDirectory(tempDir.resolve("real"));
    Path target = write(dir.resolve("doc.adoc"));
    Path link = createSymbolicLink(tempDir.resolve("link.adoc"), target);

    new AtomicFileWriter().write(link, NEW);

    assertThat(Files.isSymbolicLink(link)).isTrue();
    assertThat(Files.readSymbolicLink(link)).isEqualTo(target);
    assertThat(target).hasBinaryContent(NEW);
    assertThat(filesIn(dir)).containsExactly(target);
  }

  @Test
  void failureDuringWriteKeepsOriginalAndRemovesTemporaryFile() throws Exception {
    Path file = write("doc.adoc");
    AtomicFileWriter writer =
        new AtomicFileWriter((temp, target) -> {
          Files.write(temp, "partial".getBytes(StandardCharsets.UTF_8));
          throw new IOException("No space left on device");
        });

    assertThatThrownBy(() -> writer.write(file, NEW))
        .isInstanceOf(IOException.class)
        .hasMessage("No space left on device");

    assertThat(file).hasBinaryContent(OLD);
    assertThat(filesIn(tempDir)).containsExactly(file);
  }

  @Test
  void unsupportedAtomicMoveKeepsOriginalAndRemovesTemporaryFile() throws Exception {
    Path file = write("doc.adoc");
    AtomicFileWriter writer =
        new AtomicFileWriter((temp, target) -> {
          throw new AtomicMoveNotSupportedException(
              temp.toString(), target.toString(), "not supported");
        });

    assertThatThrownBy(() -> writer.write(file, NEW))
        .isInstanceOf(AtomicMoveNotSupportedException.class);

    assertThat(file).hasBinaryContent(OLD);
    assertThat(filesIn(tempDir)).containsExactly(file);
  }

  @Test
  void temporaryFileIsHiddenSiblingThatIsNoAsciidocFile() throws Exception {
    Path file = write("doc.adoc");
    Path[] seen = new Path[1];
    AtomicFileWriter writer =
        new AtomicFileWriter((temp, target) -> {
          seen[0] = temp;
          assertThat(temp).hasBinaryContent(NEW);
          AtomicFileWriter.ATOMIC_MOVE.move(temp, target);
        });

    writer.write(file, NEW);

    assertThat(seen[0].getParent()).isEqualTo(file.toRealPath().getParent());
    assertThat(seen[0].getFileName().toString()).startsWith(".doc.adoc.").endsWith(".tmp");
  }

  @Test
  void leftoverFromCrashedRunIsLeftAlone() throws Exception {
    Path file = write("doc.adoc");
    Path leftover = tempDir.resolve(".doc.adoc.123.tmp");
    Files.write(leftover, OLD, StandardOpenOption.CREATE_NEW);

    new AtomicFileWriter().write(file, NEW);

    assertThat(file).hasBinaryContent(NEW);
    assertThat(leftover).hasBinaryContent(OLD);
  }

  private Path write(String name) throws IOException {
    return write(tempDir.resolve(name));
  }

  private static Path write(Path file) throws IOException {
    return Files.write(file, OLD);
  }

  private static Path[] filesIn(Path dir) throws IOException {
    try (Stream<Path> files = Files.list(dir)) {
      return files.toArray(Path[]::new);
    }
  }

  private static boolean isPosix() {
    return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
  }

  static Path createSymbolicLink(Path link, Path target) {
    try {
      return Files.createSymbolicLink(link, target);
    } catch (UnsupportedOperationException | IOException e) {
      return abort("cannot create symbolic links here: " + e);
    }
  }
}
