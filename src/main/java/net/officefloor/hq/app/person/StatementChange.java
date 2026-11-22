package net.officefloor.hq.app.person;

/** A validated request to take a person's statement on a sheet. */
public record StatementChange(String sheetId, String user) {
}
