package net.officefloor.hq.app.sheet;

/** A validated pool name: trimmed, not blank, at most 200 characters. */
public record ValidPool(String name) {
}
