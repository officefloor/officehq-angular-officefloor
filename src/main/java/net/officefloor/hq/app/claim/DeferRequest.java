package net.officefloor.hq.app.claim;

/** The body of a claim's deferral: the date (yyyy-mm-dd) it is deferred until. */
public record DeferRequest(String until) {
}
