package net.officefloor.hq.app.person;

/** Body of an import of people: lines of {@code name,grade,terms,contact}. */
public record ImportPeopleRequest(String text) {
}
