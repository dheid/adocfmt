package org.drjekyll.adocfmt.internal;

import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import org.drjekyll.adocfmt.internal.text.AsciiWhitespace;

/**
 * Follows a document line by line and tells whether the next line can start a list item or
 * continues a paragraph.
 */
class ListContextTracker {

  // DOTALL: U+2028, U+2029 and U+0085 are ordinary characters for Asciidoctor, not line ends.
  private static final Pattern SECTION_TITLE = Pattern.compile("=+ .*", Pattern.DOTALL);
  private static final Pattern BLOCK_TITLE = Pattern.compile("\\.[^. ].*", Pattern.DOTALL);

  private ListContext context = ListContext.BLOCK_START;

  /** Whether the current list contains explicitly numbered items. */
  @Getter(AccessLevel.PACKAGE)
  private boolean numberedList;

  boolean isBlockStart() {
    return context == ListContext.BLOCK_START;
  }

  boolean isParagraph() {
    return context == ListContext.PARAGRAPH;
  }

  void startBlock() {
    context = ListContext.BLOCK_START;
  }

  void startNumberedItem() {
    numberedList = true;
    startListItem();
  }

  void startListItem() {
    context = ListContext.LIST;
  }

  /** Records a line that is neither a list item nor a block delimiter. */
  void follow(String line) {
    if (AsciiWhitespace.isBlank(line)) {
      context = ListContext.BLOCK_START;
    } else if (context == ListContext.BLOCK_START && !isBlockPrefix(line)) {
      context = ListContext.PARAGRAPH;
      numberedList = false;
    }
  }

  // Section titles and block metadata leave the following line at the start of a block.
  private static boolean isBlockPrefix(String line) {
    return line.startsWith("[")
        || line.startsWith(":")
        || line.startsWith("//")
        || SECTION_TITLE.matcher(line).matches()
        || BLOCK_TITLE.matcher(line).matches();
  }
}
