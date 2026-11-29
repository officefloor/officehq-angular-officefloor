package net.officefloor.hq.app.claim;

/** Body of waiving a claim's late charge: the signed-in user. */
public record WaiveRequest(String user) {
}
