package net.officefloor.hq.app.rate;

/** The rate withdrawn: its grade and from-date (null: none). */
public record RateWithdrawResponse(String grade, String from) {
}
