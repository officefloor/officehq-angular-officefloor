package net.officefloor.hq.app.claim;

/** Request body to quick-add a claim: who is acting, the person's name and the amount. */
public record QuickClaimRequest(String user, String name, String amount) {
}
