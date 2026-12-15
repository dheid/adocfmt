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

import java.util.Locale;
import java.util.ResourceBundle;
import picocli.CommandLine.IVersionProvider;

/**
 * Provides the {@code --version} output in the layout of the GNU Coding Standards, with the version
 * that Maven writes into {@code version.properties} at build time.
 */
class VersionProvider implements IVersionProvider {

  private static final String BUNDLE = "org.drjekyll.adocfmt.cli.version";

  @Override
  public String[] getVersion() {
    return new String[] {
      "adocfmt " + ResourceBundle.getBundle(BUNDLE, Locale.ROOT).getString("version"),
      "Copyright (C) 2026 Daniel Heid",
      "License Apache-2.0: Apache License, Version 2.0 <https://www.apache.org/licenses/LICENSE-2.0>",
      "This is free software: you are free to change and redistribute it.",
      "There is NO WARRANTY, to the extent permitted by law.",
      "Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")"
    };
  }
}
