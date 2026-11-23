package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the period reopened in the audit file (once the change is written). */
public class AuditPeriodReopened {

    public void audit(@Val Period period, @Val Sheet sheet, PeriodRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("PERIOD_REOPENED", sheet.getId(), Audit.user(http), "period=" + period.getName());
    }
}
