package net.officefloor.hq.app.sheet;

/** A comment on a claim: the user who wrote it (null when unnamed), the sheet's today then (yyyy-mm-dd) and its text. */
public record ClaimComment(String by, String on, String text) {
}
