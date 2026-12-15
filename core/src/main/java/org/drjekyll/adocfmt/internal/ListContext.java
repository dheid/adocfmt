package org.drjekyll.adocfmt.internal;

/** A marker-like line that continues a paragraph is paragraph text, not a list item. */
enum ListContext {
  BLOCK_START,
  PARAGRAPH,
  LIST
}
