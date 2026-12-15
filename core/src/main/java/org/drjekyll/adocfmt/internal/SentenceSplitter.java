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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/** Splits the text of a paragraph into its sentences, never inside a template tag. */
final class SentenceSplitter {

  private static final char NEXT_LINE = '\u0085';

  // Known abbreviations that end with a period but do not end a sentence
  private static final Set<String> ABBREVIATIONS =
      Set.of(
          // English -- titles and honorifics
          "mr",
          "mrs",
          "ms",
          "dr",
          "prof",
          "sr",
          "jr",
          "capt",
          "col",
          "gen",
          "gov",
          "hon",
          "maj",
          "sgt",
          "atty",
          "esq",
          // English -- Latin / scholarly
          "eg",
          "ie",
          "etc",
          "cf",
          "viz",
          "ibid",
          "nb",
          "vs",
          "al",
          "ed",
          "eds",
          "pp",
          "et",
          // English -- months
          "jan",
          "feb",
          "mar",
          "apr",
          "jun",
          "jul",
          "aug",
          "sep",
          "sept",
          "oct",
          "nov",
          "dec",
          // English -- organisations and business
          "co",
          "corp",
          "inc",
          "ltd",
          "llc",
          "bros",
          "assn",
          "assoc",
          "mfg",
          "mfr",
          "mgr",
          "dir",
          "admin",
          "govt",
          "natl",
          "intl",
          "univ",
          "dept",
          // English -- document and publishing
          "anon",
          "app",
          "bk",
          "ch",
          "diss",
          "fig",
          "intro",
          "misc",
          "no",
          "orig",
          "proc",
          "pub",
          "ref",
          "repr",
          "rev",
          "sec",
          "ser",
          "supp",
          "trans",
          "vol",
          // English -- addresses and geography
          "apt",
          "ave",
          "bldg",
          "blvd",
          "ft",
          "hwy",
          "ln",
          "mt",
          "pkwy",
          "pl",
          "rd",
          "rte",
          "st",
          "ste",
          "terr",
          // English -- general and technical
          "approx",
          "art",
          "avg",
          "cont",
          "diam",
          "est",
          "ext",
          "freq",
          "hr",
          "hrs",
          "ht",
          "max",
          "min",
          "pt",
          "qty",
          "spec",
          "sq",
          "tech",
          "temp",
          "wt",
          "yr",
          "yrs",
          // German -- general
          "ca",
          "bzw",
          "bspw",
          "bzgl",
          "dh",
          "evtl",
          "ggf",
          "ggü",
          "gem",
          "lt",
          "sog",
          "usw",
          "ua",
          "uvm",
          "va",
          "vgl",
          "zt",
          "zzt",
          "zzgl",
          "allg",
          "betr",
          "einschl",
          "entspr",
          "exkl",
          "inkl",
          "insb",
          "insg",
          "mind",
          // German -- document structure
          "abb",
          "abs",
          "abt",
          "anm",
          "aufl",
          "ebd",
          "hrsg",
          "jg",
          "jh",
          "kap",
          "nr",
          "tab");

  private SentenceSplitter() {}

  static List<String> split(String text) {
    List<String> sentences = new ArrayList<>();
    int start = 0;
    int i = 0;
    while (i < text.length()) {
      int afterTag = TemplateTags.skip(text, i);
      if (afterTag > i) {
        i = afterTag;
      } else if (text.startsWith("..", i)) {
        i = skipDots(text, i);
      } else if (isTerminator(text.charAt(i))) {
        // Unicode spaces are content: they stay on the line of the sentence they follow
        int end = skipUnicodeSpaces(text, skipClosingChars(text, i + 1));
        int next = skipWhitespace(text, end);
        if (next > end && endsSentence(text, i, next)) {
          addSentence(sentences, text.substring(start, end));
          start = next;
          i = next;
        } else {
          i++;
        }
      } else {
        i++;
      }
    }
    addSentence(sentences, text.substring(start));
    return sentences;
  }

  private static void addSentence(List<String> sentences, String text) {
    String sentence = text.trim();
    if (!sentence.isEmpty()) {
      sentences.add(sentence);
    }
  }

  private static int skipDots(String text, int from) {
    int i = from;
    while (i < text.length() && text.charAt(i) == '.') {
      i++;
    }
    return i;
  }

  private static int skipClosingChars(String text, int from) {
    int i = from;
    while (i < text.length() && isSentenceClosingChar(text.charAt(i))) {
      i++;
    }
    return i;
  }

  private static int skipUnicodeSpaces(String text, int from) {
    int i = from;
    while (i < text.length() && isUnicodeSpace(text.charAt(i))) {
      i++;
    }
    return i;
  }

  // Space, line and paragraph separators and NEXT LINE, which Asciidoctor keeps as content.
  private static boolean isUnicodeSpace(char c) {
    return !AsciiWhitespace.isWhitespace(c) && (Character.isSpaceChar(c) || c == NEXT_LINE);
  }

  private static int skipWhitespace(String text, int from) {
    int i = from;
    while (i < text.length() && AsciiWhitespace.isWhitespace(text.charAt(i))) {
      i++;
    }
    return i;
  }

  private static boolean isTerminator(char c) {
    return c == '.' || c == '!' || c == '?';
  }

  // '!' and '?' always end a sentence. For '.' require that no abbreviation precedes it and that
  // uppercase or a digit follows.
  private static boolean endsSentence(String text, int terminator, int next) {
    return text.charAt(terminator) != '.'
        || (!isAbbreviationContext(text, terminator)
            && (next >= text.length()
                || Character.isUpperCase(text.charAt(next))
                || Character.isDigit(text.charAt(next))));
  }

  private static boolean isAbbreviationContext(String text, int dotPos) {
    if (dotPos > 0 && Character.isDigit(text.charAt(dotPos - 1))) {
      return true;
    }
    int wordStart = dotPos - 1;
    while (wordStart >= 0 && Character.isLetter(text.charAt(wordStart))) {
      wordStart--;
    }
    wordStart++;
    if (wordStart >= dotPos) {
      return false;
    }
    String word = text.substring(wordStart, dotPos);
    return word.length() == 1
        || ABBREVIATIONS.contains(word.toLowerCase(Locale.ROOT)); // Initials (e.g., A. Smith)
  }

  private static boolean isSentenceClosingChar(char c) {
    return c == ')' || c == ']' || c == '"' || c == '\'' || c == '\u2019' || c == '\u201D';
  }
}
