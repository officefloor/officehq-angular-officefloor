package net.officefloor.hq.app.period;

/** Body of an openings paste: the signed-in user and the pasted text, one opening per line as name,period,amount. */
public record OpeningRequest(String user, String text) {
}
