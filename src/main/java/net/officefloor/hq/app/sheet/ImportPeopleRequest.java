package net.officefloor.hq.app.sheet;

/** Body of an import of people: lines of {@code name,grade,terms,contact} (terms and contact may be blank or absent). */
public record ImportPeopleRequest(String text) {
}
