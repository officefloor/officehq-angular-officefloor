package net.officefloor.hq.app.person;

/** An approver once validated: the user name (trimmed; null when blank: no approver). */
public record ApproverFields(String user) {
}
