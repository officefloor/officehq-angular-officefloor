package net.officefloor.hq.app.rate;

/** A rate as the screen shows it: the grade, its percent with two decimals and its from-date ("" from the start) and its to-date ("" no end), and how many versions it has; a forward-only rate carries forwardAfter (null: it applies to every claim) and the version it replaced (older). */
public record RateResponse(String grade, String pct, String from, String to, int version, Long forwardAfter,
        RateResponse older) {
    public static RateResponse from(Rate r) {
        return new RateResponse(r.grade(), r.pct(), r.from() == null ? "" : r.from().toString(), r.to() == null ? "" : r.to().toString(),
                Math.max(1, r.version()), r.forwardAfter(), r.older() == null ? null : from(r.older()));
    }
}
