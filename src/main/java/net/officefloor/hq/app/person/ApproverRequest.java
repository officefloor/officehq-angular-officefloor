package net.officefloor.hq.app.person;

/** Body of setting a person's approver: the signed-in user and the approver's user name (blank clears it). */
public record ApproverRequest(String user, String approver) {
}
