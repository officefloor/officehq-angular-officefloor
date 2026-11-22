package net.officefloor.hq.app.person;

/** Request body to name a user as a person's approver (blank: none), and who is acting. */
public record ApproverRequest(String user, String approver) {
}
