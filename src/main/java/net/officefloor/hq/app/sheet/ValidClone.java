package net.officefloor.hq.app.sheet;

/** A clone that passed its checks: this sheet, the steward cloning it and the (never used) sheet to clone it to. */
public record ValidClone(String sheetId, String user, String toSheetId) {
}
