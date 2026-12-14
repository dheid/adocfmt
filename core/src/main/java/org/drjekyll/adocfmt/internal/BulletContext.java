package org.drjekyll.adocfmt.internal;

/** A bullet-like line that continues a paragraph is paragraph text, not a list item. */
enum BulletContext {
  BLOCK_START,
  PARAGRAPH,
  LIST
}
