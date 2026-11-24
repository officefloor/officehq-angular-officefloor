package net.officefloor.hq.app.claim;

/** The body of a claim's deferral: the date (yyyy-mm-dd) it is deferred until, and the user. */
public record ClaimDeferRequest(String until, String user) {
}
