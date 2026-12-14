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
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;

/**
 * Replaces the content of a file atomically (CLI-ROB-2 to CLI-ROB-4 of {@code
 * docs/cli-guidelines.md}): the new content goes to a temporary file next to the target, is synced
 * to disk, gets the target's POSIX permissions and is then renamed over the target. A failure at
 * any step leaves the target untouched and removes the temporary file.
 *
 * <p>Symbolic links are resolved first, so a link stays a link and its target is replaced. Because
 * the target gets a new inode, other hard links to it keep the old content, and owner, group, ACLs
 * and extended attributes beyond the POSIX permissions are not copied.
 */
final class AtomicFileWriter {

  /** Moves a temporary file over its target. */
  @FunctionalInterface
  interface Mover {
    void move(Path temp, Path target) throws IOException;
  }

  /** The production move: an atomic rename that replaces the target. */
  static final Mover ATOMIC_MOVE =
      (temp, target) -> Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);

  private final Mover mover;

  AtomicFileWriter() {
    this(ATOMIC_MOVE);
  }

  /** Creates a writer with another final step; tests use it to inject failures. */
  AtomicFileWriter(Mover mover) {
    this.mover = mover;
  }

  /**
   * Replaces the content of {@code file}, following symbolic links.
   *
   * @throws IOException if any step fails; {@code file} then keeps its old content
   */
  void write(Path file, byte[] content) throws IOException {
    Path target = file.toRealPath();
    Path temp =
        Files.createTempFile(targetDirectory(target), "." + target.getFileName() + ".", ".tmp");
    // Removes the file if the JVM is stopped (Ctrl-C, SIGTERM) before the finally block runs.
    temp.toFile().deleteOnExit();
    try {
      try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
        ByteBuffer buffer = ByteBuffer.wrap(content);
        while (buffer.hasRemaining()) {
          channel.write(buffer);
        }
        channel.force(true);
      }
      copyPermissions(target, temp);
      mover.move(temp, target);
    } finally {
      Files.deleteIfExists(temp);
    }
  }

  /**
   * Returns the directory the temporary file for {@code file} is created in: the directory of the
   * file after resolving symbolic links, so the rename stays on one file system.
   */
  static Path targetDirectory(Path file) throws IOException {
    Path parent = file.toRealPath().getParent();
    if (parent == null) {
      throw new IllegalStateException("A real path of a regular file has a parent: " + file);
    }
    return parent;
  }

  private static void copyPermissions(Path from, Path to) throws IOException {
    PosixFileAttributeView view = Files.getFileAttributeView(from, PosixFileAttributeView.class);
    if (view != null) {
      Files.setPosixFilePermissions(to, view.readAttributes().permissions());
    }
  }
}
