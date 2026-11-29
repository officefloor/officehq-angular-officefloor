package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records each generated period in the audit file as an added period, in month order. */
public class RecordPeriodsGenerated {
    public void record(@Val ValidGenerate request, @Val GeneratedPeriods made, Audit audit) {
        for (Period period : made.periods()) {
            audit.record("PERIOD_ADDED sheet=" + period.sheetId() + " by=" + request.user() + " period="
                    + period.name() + " from=" + period.from() + " to=" + period.to());
        }
    }
}
