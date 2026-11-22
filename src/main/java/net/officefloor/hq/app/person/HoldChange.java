package net.officefloor.hq.app.person;

/** A validated hold or release of a person. */
public record HoldChange(String sheetId, String user, boolean held) {
}
