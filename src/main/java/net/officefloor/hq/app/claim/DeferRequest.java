package net.officefloor.hq.app.claim;

/** Body of deferring a claim: the date (yyyy-MM-dd) it is deferred until. */
public record DeferRequest(String until) {
}
