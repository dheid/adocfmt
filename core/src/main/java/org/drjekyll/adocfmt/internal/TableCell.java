package org.drjekyll.adocfmt.internal;

/** A table cell: the specifier in front of its pipe and the trimmed content behind it. */
record TableCell(String specifier, String content) {}
