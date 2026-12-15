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

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;

/**
 * Decodes file contents strictly and rejects input that is not text (CLI-IO-5 of
 * docs/cli-guidelines.md), because ICU's charset detector finds a charset even for binary data.
 */
final class TextDecoder {

  private TextDecoder() {}

  /**
   * Decodes {@code input} in {@code charset}.
   *
   * @throws UndetectableCharsetException if the bytes are not valid in {@code charset}, or the text
   *     contains a control character other than TAB, LF, VT, FF and CR
   */
  static String decode(byte[] input, Charset charset) throws UndetectableCharsetException {
    String text;
    try {
      text =
          charset
              .newDecoder()
              .onMalformedInput(CodingErrorAction.REPORT)
              .onUnmappableCharacter(CodingErrorAction.REPORT)
              .decode(ByteBuffer.wrap(input))
              .toString();
    } catch (CharacterCodingException e) {
      UndetectableCharsetException undetectable = new UndetectableCharsetException();
      undetectable.initCause(e);
      throw undetectable;
    }
    if (text.chars().anyMatch(TextDecoder::isForbiddenControl)) {
      throw new UndetectableCharsetException();
    }
    return text;
  }

  private static boolean isForbiddenControl(int c) {
    return c < ' ' && (c < '\t' || c > '\r');
  }
}
