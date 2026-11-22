package net.officefloor.hq.app.person;

/** A validated request to name a user as a person's approver (trimmed; "" for none). */
public record ApproverChange(String sheetId, String user, String approver) {
}
