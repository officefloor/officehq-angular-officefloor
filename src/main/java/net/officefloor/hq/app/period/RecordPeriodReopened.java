package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the period just reopened (PERIOD_REOPENED); the period goes on. */
public class RecordPeriodReopened {
    public Period record(@Parameter Period period, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERIOD_REOPENED", period.sheetId(), AuditLine.user(request),
                "period=" + period.name()));
        return period;
    }
}
