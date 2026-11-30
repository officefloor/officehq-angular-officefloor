package net.officefloor.hq.app.rate;

/** Body of a withdrawal of a rate's newest version: the signed-in user and the from-date (blank for the beginning of time). */
public record RateWithdrawRequest(String user, String from) {
}
