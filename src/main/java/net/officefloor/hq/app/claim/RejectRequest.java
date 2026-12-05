package net.officefloor.hq.app.claim;

/** Why a steward rejects a PENDING claim. */
public record RejectRequest(String reason) {
}
