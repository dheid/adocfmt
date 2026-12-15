package org.drjekyll.adocfmt;

/** Defines the bullet that list bullet normalisation gives unordered list items. */
public enum ListBullet {
  /** The asterisk {@code * }, the only bullet that also marks nested levels ({@code **}). */
  ASTERISK,
  /** The hyphen {@code - }, which has a single level; nested {@code **} items keep theirs. */
  HYPHEN
}
