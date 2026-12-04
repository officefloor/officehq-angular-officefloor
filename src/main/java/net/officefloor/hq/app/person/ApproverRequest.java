package net.officefloor.hq.app.person;

/** Body of setting a person's approver: a user name (blank: no approver). */
public record ApproverRequest(String user) {
}
