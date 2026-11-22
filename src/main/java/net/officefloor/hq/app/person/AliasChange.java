package net.officefloor.hq.app.person;

/** A validated request to give a person an alias (trimmed, not blank). */
public record AliasChange(String sheetId, String user, String alias) {
}
