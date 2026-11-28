package net.officefloor.hq.app.claim;

/** Who defers a claim, and the date (yyyy-mm-dd, after the sheet's today) it is deferred until. */
public record ClaimDeferRequest(String by, String until) {
}
