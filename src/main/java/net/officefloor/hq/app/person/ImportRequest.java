package net.officefloor.hq.app.person;

/** Who imports, and the pasted text: one person per line as name,grade,terms,contact. */
public record ImportRequest(String by, String text) {
}
