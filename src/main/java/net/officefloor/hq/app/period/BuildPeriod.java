package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store a new period, refused when its name is taken or it overlaps another, and record it. */
public class BuildPeriod {
    public void build(@Val PeriodChange change, PeriodRepository repository, Audit audit, Out<Period> periodOut)
            throws InvalidPeriodException {
        repository.lockSheet(change.sheetId());
        if (repository.find(change.sheetId(), change.name()).isPresent()) {
            throw new InvalidPeriodException("A period named " + change.name() + " is already on the sheet");
        }
        if (repository.overlaps(change.sheetId(), change.from(), change.to())) {
            throw new InvalidPeriodException("The period overlaps another period");
        }
        repository.insert(change.sheetId(), change.name(), change.from(), change.to(), change.cap());
        Period period = repository.find(change.sheetId(), change.name()).orElseThrow();
        audit.record("PERIOD_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " period=" + period.name() + " from=" + period.from() + " to=" + period.to()
                + (period.cap() == null ? "" : " cap=" + period.cap()));
        periodOut.set(period);
    }
}
