package net.officefloor.hq.app.person;

/** A checked alias to add: its sheet, the signed-in user and the alias without surrounding spaces. */
public record ValidAlias(String sheetId, String user, String alias) {
}
