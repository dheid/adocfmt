package org.drjekyll.adocfmt.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class FrontMatterTest {

  @Test
  void emptyDocumentHasNoFrontMatter() {
    assertThat(FrontMatter.length(List.of())).isZero();
  }

  @Test
  void countsBothDelimiterLines() {
    assertThat(FrontMatter.length(List.of("---", "title: Foo", "---", "= Doc"))).isEqualTo(3);
  }

  @Test
  void emptyFrontMatter() {
    assertThat(FrontMatter.length(List.of("---", "---"))).isEqualTo(2);
  }

  @Test
  void endsAtFirstClosingDelimiter() {
    assertThat(FrontMatter.length(List.of("---", "a: 1", "---", "b: 2", "---"))).isEqualTo(3);
  }

  @Test
  void unclosedBlockIsNoFrontMatter() {
    assertThat(FrontMatter.length(List.of("---", "title: Foo"))).isZero();
  }

  @Test
  void mustStartOnFirstLine() {
    assertThat(FrontMatter.length(List.of("", "---", "title: Foo", "---"))).isZero();
  }

  @Test
  void delimiterMustBeExactlyThreeDashes() {
    assertThat(FrontMatter.length(List.of("--- ", "title: Foo", "---"))).isZero();
    assertThat(FrontMatter.length(List.of("----", "title: Foo", "----"))).isZero();
    assertThat(FrontMatter.length(List.of("---", "title: Foo", "--- "))).isZero();
  }
}
