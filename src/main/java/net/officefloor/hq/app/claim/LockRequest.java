package net.officefloor.hq.app.claim;

/** Body of opening or cancelling a claim's editor: the signed-in user. */
public record LockRequest(String user) {
}
