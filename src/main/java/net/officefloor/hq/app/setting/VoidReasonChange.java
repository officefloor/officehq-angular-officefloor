package net.officefloor.hq.app.setting;

/** A validated void reason (trimmed) to add to a sheet by a user. */
public record VoidReasonChange(String sheetId, String user, String reason) {
}
