package net.officefloor.hq.app.claim;

/** Body of a quick-add: the signed-in user, the person's name as typed and the claim's amount. */
public record QuickAddRequest(String user, String name, String amount) {
}
