package net.officefloor.hq.app.rate;

/** A rate as the screen shows it: the grade, its percent with two decimals and its from-date ("" from the start). */
public record RateResponse(String grade, String pct, String from) {
    public static RateResponse from(Rate r) {
        return new RateResponse(r.grade(), r.pct(), r.from() == null ? "" : r.from().toString());
    }
}
