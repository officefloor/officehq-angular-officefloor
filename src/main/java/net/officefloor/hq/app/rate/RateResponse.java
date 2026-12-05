package net.officefloor.hq.app.rate;

/** A rate as the screen shows it: the grade, its percent with two decimals and its from-date ("" from the start) and its to-date ("" no end), and how many versions it has. */
public record RateResponse(String grade, String pct, String from, String to, int version) {
    public static RateResponse from(Rate r) {
        return new RateResponse(r.grade(), r.pct(), r.from() == null ? "" : r.from().toString(), r.to() == null ? "" : r.to().toString(),
                Math.max(1, r.version()));
    }
}
