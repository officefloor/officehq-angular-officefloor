package net.officefloor.hq.app.claim;

/** Who opens (locks) or cancels (unlocks) a claim's editor. */
public record ClaimLockRequest(String by) {
}
