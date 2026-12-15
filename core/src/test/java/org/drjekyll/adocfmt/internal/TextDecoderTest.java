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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UnsupportedEncodingException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import org.drjekyll.adocfmt.NonTextInputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TextDecoderTest {

  @Test
  void decodesValidText() throws Exception {
    byte[] input = "= Größe\n".getBytes(StandardCharsets.UTF_8);

    assertThat(TextDecoder.decode(input, StandardCharsets.UTF_8)).isEqualTo("= Größe\n");
  }

  @ParameterizedTest
  @ValueSource(strings = {"\t", "\n", "\u000B", "\f", "\r"})
  void acceptsWhitespaceControlCharacters(String control) throws Exception {
    byte[] input = ("a" + control + "b").getBytes(StandardCharsets.UTF_8);

    assertThat(TextDecoder.decode(input, StandardCharsets.UTF_8)).isEqualTo("a" + control + "b");
  }

  @ParameterizedTest
  @ValueSource(strings = {"\u0000", "\u0001", "\u0008", "\u000E", "\u001B", "\u001F"})
  void rejectsOtherControlCharacters(String control) {
    byte[] input = ("a" + control + "b").getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> TextDecoder.decode(input, StandardCharsets.UTF_8))
        .isInstanceOf(NonTextInputException.class)
        .hasMessage("input is not text in charset UTF-8");
  }

  @Test
  void rejectsMalformedInput() {
    byte[] input = {'a', (byte) 0xC3, 'b'};

    assertThatThrownBy(() -> TextDecoder.decode(input, StandardCharsets.UTF_8))
        .isInstanceOf(NonTextInputException.class)
        .hasMessage("input is not text in charset UTF-8");
  }

  @Test
  void keepsTheCauseOfMalformedInput() {
    byte[] input = {'a', (byte) 0xC3, 'b'};

    assertThatThrownBy(() -> TextDecoder.decode(input, StandardCharsets.UTF_8))
        .hasCauseInstanceOf(MalformedInputException.class);
  }

  @Test
  // The detector returns no match for some input; the test passes that result directly.
  void rejectsInputWithoutDetectedCharset() {
    assertThatThrownBy(() -> TextDecoder.charsetOf(null))
        .isInstanceOf(NonTextInputException.class)
        .hasMessage("no charset detected for the input");
  }

  @Test
  void rejectsCharsetUnknownToTheJvm() {
    assertThatThrownBy(() -> TextDecoder.forName("x-unknown-charset"))
        .isExactlyInstanceOf(UnsupportedEncodingException.class)
        .hasMessage("x-unknown-charset");
  }

  @Test
  void detectsCharsetOfText() throws Exception {
    byte[] input = "= Title\n\nSome text.\n".getBytes(StandardCharsets.UTF_8);

    assertThat(TextDecoder.detectCharset(input)).isEqualTo(StandardCharsets.ISO_8859_1);
  }

  @Test
  void acceptsUtf16WhoseBytesContainNul() throws Exception {
    byte[] input = "= Title\n".getBytes(StandardCharsets.UTF_16);

    assertThat(TextDecoder.decode(input, StandardCharsets.UTF_16)).isEqualTo("= Title\n");
  }
}
