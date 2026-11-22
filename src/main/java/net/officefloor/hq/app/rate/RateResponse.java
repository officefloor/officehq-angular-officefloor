package net.officefloor.hq.app.rate;

/**
 * A grade's rate as the screen receives it: the percent with two decimals, its from-date (null: from the beginning of
 * time) and how many versions it has (null where not known). Among the rates in force, {@code claimsAfter} and
 * {@code claimsThrough} bound the ids of the claims the rate prices (null: no bound) — a forward-only rate prices only
 * the claims added after it was saved; {@code claimsThrough} is null for the rates in force now.
 */
public record RateResponse(String grade, String rate, String from, String to, Integer version, Long claimsAfter,
        Long claimsThrough) {
    public static RateResponse from(Rate r) {
        return from(r, null);
    }

    public static RateResponse from(Rate r, Integer version) {
        return forClaims(r, version, null, null);
    }

    public static RateResponse forClaims(Rate r, Integer version, Long claimsAfter, Long claimsThrough) {
        return new RateResponse(r.grade(), r.pct().toPlainString(), r.from() == null ? null : r.from().toString(),
                r.to() == null ? null : r.to().toString(), version, claimsAfter, claimsThrough);
    }
}
