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

/**
 * A file that was read and formatted, ready to be written, compared or printed.
 *
 * @param file the file
 * @param charset the charset the file was read with and is written with
 * @param originalText the content as read
 * @param formattedText the formatted content
 * @param changed whether the encoded formatted content differs from the bytes read
 */
record PreparedFile(
    Path file, Charset charset, String originalText, String formattedText, boolean changed) {}
