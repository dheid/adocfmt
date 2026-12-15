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
package org.drjekyll.adocfmt;

import java.io.UnsupportedEncodingException;

/**
 * Thrown when raw input is not text: no charset can be detected for it, its bytes are invalid in
 * the detected charset, or it contains a control character other than TAB, LF, VT, FF and CR.
 *
 * <p>It extends {@link UnsupportedEncodingException}, which {@link
 * AsciidocFormatter#format(byte[])} already declares, so that callers that handle an undecodable
 * input keep working unchanged.
 */
public class NonTextInputException extends UnsupportedEncodingException {

  private static final long serialVersionUID = 1L;

  /**
   * Constructs a new exception with the specified detail message.
   *
   * @param message a human-readable description of the problem
   */
  public NonTextInputException(String message) {
    super(message);
  }
}
