package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;

/** Sets a checked rate exactly as the rate form does: stores it, writes RATE_SET and reports the figures it changed. */
public final class RateSetter {
    private RateSetter() {
    }

    /**
     * Set the rate. One with a from-date on or after the sheet's today is forward-only: it applies only to
     * claims added after it is saved.
     */
    public static RateResponse apply(String id, String by, RateFields.Parsed r, LocalDate today, RateRepository rates,
            Audit audit, Rollup rollup) {
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        boolean forwardOnly = r.from() != null && today != null && !r.from().isBefore(today);
        int version = rates.set(id, r.grade(), r.from(), r.to(), r.pct(), forwardOnly);
        String shown = r.pct().toPlainString();
        String fromShown = r.from() == null ? null : r.from().toString();
        String toShown = r.to() == null ? null : r.to().toString();
        audit.record("RATE_SET sheet=" + id + " by=" + by + " grade=" + r.grade() + " rate=" + shown
                + (fromShown == null ? "" : " from=" + fromShown)
                + (toShown == null ? "" : " to=" + toShown));
        rollup.report(id, by, figuresBefore);
        RateResponse stored = rates.one(id, r.grade(), r.from());
        return stored != null ? stored : new RateResponse(r.grade(), shown, fromShown, toShown, version);
    }
}
