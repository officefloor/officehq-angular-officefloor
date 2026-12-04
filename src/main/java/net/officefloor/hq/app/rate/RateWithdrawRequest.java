package net.officefloor.hq.app.rate;

/** Body of withdrawing a rate: its grade and from-date (blank: the rate from the start). */
public record RateWithdrawRequest(String grade, String from) {
}
