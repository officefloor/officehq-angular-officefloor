package net.officefloor.hq.app.person;

/** A validated request to name a patron for a person. */
public record PatronChange(String sheetId, String user, String patronId) {
}
