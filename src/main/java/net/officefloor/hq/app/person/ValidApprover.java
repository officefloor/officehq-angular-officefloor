package net.officefloor.hq.app.person;

/** A checked approver of a person: who sets it and the approver's user name (blank for none). */
public record ValidApprover(String sheetId, String user, String approver) {
}
