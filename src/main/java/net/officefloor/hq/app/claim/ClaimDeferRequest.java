package net.officefloor.hq.app.claim;

/** Request body to defer a claim: who is acting and the date (yyyy-mm-dd) it is deferred until. */
public record ClaimDeferRequest(String user, String until) {
}
