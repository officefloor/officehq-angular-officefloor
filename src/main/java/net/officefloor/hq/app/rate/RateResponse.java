package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen receives it: the percent with two decimals, its from-date (null: from the beginning of
 * time) and how many versions it has (null where not known).
 */
public record RateResponse(String grade, String rate, String from, String to, Integer version) {
    public static RateResponse from(Rate r) {
        return from(r, null);
    }

    public static RateResponse from(Rate r, Integer version) {
        return new RateResponse(r.grade(), r.pct().toPlainString(), r.from() == null ? null : r.from().toString(),
                r.to() == null ? null : r.to().toString(), version);
    }
}
