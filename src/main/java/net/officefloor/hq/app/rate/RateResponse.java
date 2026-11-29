package net.officefloor.hq.app.rate;

/** A grade's rate as the screen sees it: the percent with two decimals. */
public record RateResponse(String grade, String pct) {

    static RateResponse from(Rate rate) {
        return new RateResponse(rate.grade(), rate.pct().toPlainString());
    }
}
