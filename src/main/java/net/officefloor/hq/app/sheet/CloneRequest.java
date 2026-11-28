package net.officefloor.hq.app.sheet;

/** Who clones the sheet, and the never-used sheet id to clone it to. */
public record CloneRequest(String by, String to) {
}
