package net.officefloor.hq.app.sheet;

/** A validated claim comment: trimmed, not blank, at most 2000 characters. */
public record ValidComment(String text) {
}
