package net.officefloor.hq.app.person;

/** Request body to import people: who is acting and the pasted lines of name,grade,terms,contact. */
public record ImportPeopleRequest(String user, String text) {
}
