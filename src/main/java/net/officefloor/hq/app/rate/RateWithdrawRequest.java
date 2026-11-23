package net.officefloor.hq.app.rate;

/** Request body to withdraw a rate's newest version: who is acting and the rate's from-date (blank or "start": none). */
public record RateWithdrawRequest(String user, String from) {
}
