package net.officefloor.hq.app.person;

/** The body of setting a person's approver: who sets it and the approver's user name (blank clears it). */
public record ApproverRequest(String user, String approver) {
}
