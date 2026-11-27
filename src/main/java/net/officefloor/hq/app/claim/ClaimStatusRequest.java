package net.officefloor.hq.app.claim;

/** Who changes a claim's status, and how: open, settle or void. */
public record ClaimStatusRequest(String by, String action) {
}
