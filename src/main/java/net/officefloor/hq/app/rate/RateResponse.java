package net.officefloor.hq.app.rate;

/** A grade's rate as the screen receives it: the percent with two decimals and its from-date (null: from the beginning of time). */
public record RateResponse(String grade, String rate, String from) {
    public static RateResponse from(Rate r) {
        return new RateResponse(r.grade(), r.pct().toPlainString(), r.from() == null ? null : r.from().toString());
    }
}
