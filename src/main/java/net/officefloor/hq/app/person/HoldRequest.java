package net.officefloor.hq.app.person;

/** Who puts a person on hold, or takes them off it. */
public record HoldRequest(String by) {
}
