package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the period just added (PERIOD_ADDED); the period goes on to the next step. */
public class RecordPeriodAdded {
    public Period record(@Parameter Period period, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERIOD_ADDED", period.sheetId(), AuditLine.user(request),
                "period=" + period.name(), "from=" + period.from(), "to=" + period.to()));
        return period;
    }
}
