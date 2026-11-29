package net.officefloor.hq.app.person;

/** Body of an import of people: the signed-in user and the pasted text, one person per line as name,grade,terms,contact. */
public record ImportRequest(String user, String text) {
}
