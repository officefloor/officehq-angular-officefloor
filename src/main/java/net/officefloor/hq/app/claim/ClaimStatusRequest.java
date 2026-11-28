package net.officefloor.hq.app.claim;

/** Who changes a claim's status, and how: open, settle, void, approve or reject (with a reason). */
public record ClaimStatusRequest(String by, String action, String reason) {
}
