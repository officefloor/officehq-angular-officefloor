package net.officefloor.hq.app.person;

/** Body of a people import: lines of name,grade,terms,contact (terms and contact may be absent or blank). */
public record ImportRequest(String text) {
}
