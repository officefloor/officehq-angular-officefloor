package net.officefloor.hq.app.person;

/** A validated approver change: the signed-in user and the approver (null: none). */
public record ValidApprover(String user, String approver) {
}
