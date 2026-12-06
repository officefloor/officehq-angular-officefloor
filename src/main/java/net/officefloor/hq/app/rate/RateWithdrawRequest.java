package net.officefloor.hq.app.rate;

/** The body of withdrawing a grade's rate: the from-date of the rate (blank: the one from the start). */
public record RateWithdrawRequest(String from) {
}
