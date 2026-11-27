package net.officefloor.hq.app.sheet;

/** The body of an import of people: lines of name,grade,terms,contact (terms and contact may be absent or blank). */
public record ImportPeopleRequest(String text) {
}
