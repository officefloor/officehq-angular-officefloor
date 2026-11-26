package net.officefloor.hq.app.sheet;

/** The body of a claim status change: the action, one of open, settle or void. */
public record ClaimStatusRequest(String action) {
}
