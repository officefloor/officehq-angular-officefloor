package net.officefloor.hq.app.person;

/** Who sets a person's approver, and the approver's user name (blank: none). */
public record ApproverRequest(String by, String user) {
}
