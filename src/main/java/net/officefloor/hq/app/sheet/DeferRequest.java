package net.officefloor.hq.app.sheet;

/** Body of a deferral of a claim: the date it is deferred until, yyyy-MM-dd. */
public record DeferRequest(String until) {
}
