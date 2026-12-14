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

/**
 * @param raw the line content without its {@code \n} terminator
 * @param terminated whether the line ends with {@code \n}
 */
record DiffLine(String raw, boolean terminated) {
  String display() {
    return raw.endsWith("\r") ? raw.substring(0, raw.length() - 1) : raw;
  }
}
