package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;

/** Sets a checked rate exactly as the rate form does: stores it, writes RATE_SET and reports the figures it changed. */
public final class RateSetter {
    private RateSetter() {
    }

    public static RateResponse apply(String id, String by, RateFields.Parsed r, RateRepository rates, Audit audit, Rollup rollup) {
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        int version = rates.set(id, r.grade(), r.from(), r.to(), r.pct());
        String shown = r.pct().toPlainString();
        String fromShown = r.from() == null ? null : r.from().toString();
        String toShown = r.to() == null ? null : r.to().toString();
        audit.record("RATE_SET sheet=" + id + " by=" + by + " grade=" + r.grade() + " rate=" + shown
                + (fromShown == null ? "" : " from=" + fromShown)
                + (toShown == null ? "" : " to=" + toShown));
        rollup.report(id, by, figuresBefore);
        return new RateResponse(r.grade(), shown, fromShown, toShown, version);
    }
}
