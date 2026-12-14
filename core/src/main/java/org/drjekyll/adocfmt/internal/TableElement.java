package org.drjekyll.adocfmt.internal;

/** One entry between the delimiters of a table: a row or a comment line. */
sealed interface TableElement permits TableRow, TableCommentLine {}
