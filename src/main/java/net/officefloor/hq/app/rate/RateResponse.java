package net.officefloor.hq.app.rate;

/** A grade's rate as the screen receives it: the percent with two decimals. */
public record RateResponse(String grade, String rate) {
    public static RateResponse from(Rate r) {
        return new RateResponse(r.grade(), r.pct().toPlainString());
    }
}
