package net.officefloor.hq.app.sheet;

/** Body of withdrawing a rate: its grade and its from-date (yyyy-MM-dd), blank for the rate with no from-date. */
public record WithdrawRateRequest(String grade, String from) {
}
