package net.officefloor.hq.app.person;

/** The body of an import of people: lines of name,grade,terms,contact and who makes the change. */
public record ImportRequest(String text, String user) {
}
