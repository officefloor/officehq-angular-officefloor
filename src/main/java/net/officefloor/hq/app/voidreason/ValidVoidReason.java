package net.officefloor.hq.app.voidreason;

/** A checked add of a void reason: who adds it, the sheet and the reason (trimmed, single spaced). */
public record ValidVoidReason(String user, String sheetId, String reason) {
}
