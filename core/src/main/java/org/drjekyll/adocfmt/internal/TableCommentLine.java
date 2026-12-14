package org.drjekyll.adocfmt.internal;

/** A comment line between the rows of a table, kept as it is. */
record TableCommentLine(String content) implements TableElement {}
