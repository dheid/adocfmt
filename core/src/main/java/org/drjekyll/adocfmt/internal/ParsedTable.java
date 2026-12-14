package org.drjekyll.adocfmt.internal;

import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/** The rows and comment lines of one table, in source order. */
@Getter(AccessLevel.PACKAGE)
final class ParsedTable {
  private final List<TableElement> elements = new ArrayList<>();

  @Setter(AccessLevel.PACKAGE)
  private boolean implicitHeader;

  List<TableRow> rows() {
    return elements.stream().filter(TableRow.class::isInstance).map(TableRow.class::cast).toList();
  }
}
