package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen sees it: the percent with two decimals and its from-date (yyyy-mm-dd,
 * null for the beginning of time).
 */
public record RateResponse(String grade, String pct, String from) {

    static RateResponse from(Rate rate) {
        return new RateResponse(rate.grade(), rate.pct().toPlainString(),
                rate.from() == null ? null : rate.from().toString());
    }
}
