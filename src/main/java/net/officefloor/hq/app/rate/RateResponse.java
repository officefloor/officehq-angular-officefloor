package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen sees it: the percent with two decimals and its from-date (yyyy-mm-dd,
 * null for the beginning of time) and its to-date (yyyy-mm-dd, null for no end).
 */
public record RateResponse(String grade, String pct, String from, String to) {

    static RateResponse from(Rate rate) {
        return new RateResponse(rate.grade(), rate.pct().toPlainString(),
                rate.from() == null ? null : rate.from().toString(),
                rate.to() == null ? null : rate.to().toString());
    }
}
