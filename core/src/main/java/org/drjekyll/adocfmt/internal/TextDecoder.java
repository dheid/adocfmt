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
package org.drjekyll.adocfmt.internal;

import com.ibm.icu.text.CharsetDetector;
import com.ibm.icu.text.CharsetMatch;
import java.io.UnsupportedEncodingException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import org.drjekyll.adocfmt.NonTextInputException;
import org.jspecify.annotations.Nullable;

/**
 * Decodes raw input strictly and rejects input that is not text, because ICU's charset detector
 * finds a charset even for binary data.
 */
public final class TextDecoder {

  private TextDecoder() {}

  /**
   * Detects the charset of {@code input}.
   *
   * @param input the raw bytes
   * @return the detected charset
   * @throws NonTextInputException if no charset can be detected
   * @throws UnsupportedEncodingException if the detected charset is not supported by the JVM
   */
  public static Charset detectCharset(byte[] input) throws UnsupportedEncodingException {
    return charsetOf(new CharsetDetector().setText(input).detect());
  }

  static Charset charsetOf(@Nullable CharsetMatch match) throws UnsupportedEncodingException {
    if (match == null) {
      throw new NonTextInputException("no charset detected for the input");
    }
    return forName(match.getName());
  }

  static Charset forName(String charsetName) throws UnsupportedEncodingException {
    try {
      return Charset.forName(charsetName);
    } catch (IllegalArgumentException e) {
      // Same exception as the String constructor that takes a charset name.
      UnsupportedEncodingException unsupported = new UnsupportedEncodingException(charsetName);
      unsupported.initCause(e);
      throw unsupported;
    }
  }

  /**
   * Decodes {@code input} in {@code charset}.
   *
   * @param input the raw bytes
   * @param charset the charset to decode them in
   * @return the decoded text
   * @throws NonTextInputException if the bytes are not valid in {@code charset}, or the text
   *     contains a control character other than TAB, LF, VT, FF and CR
   */
  public static String decode(byte[] input, Charset charset) throws NonTextInputException {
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
      NonTextInputException nonText = notText(charset);
      nonText.initCause(e);
      throw nonText;
    }
    if (text.chars().anyMatch(TextDecoder::isForbiddenControl)) {
      throw notText(charset);
    }
    return text;
  }

  private static NonTextInputException notText(Charset charset) {
    return new NonTextInputException("input is not text in charset " + charset.name());
  }

  private static boolean isForbiddenControl(int c) {
    return c < ' ' && (c < '\t' || c > '\r');
  }
}
