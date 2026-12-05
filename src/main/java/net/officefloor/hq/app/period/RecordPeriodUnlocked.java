package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the period just unlocked (PERIOD_UNLOCKED); the period goes on. */
public class RecordPeriodUnlocked {
    public Period record(@Parameter Period period, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERIOD_UNLOCKED", period.sheetId(), AuditLine.user(request),
                "period=" + period.name()));
        return period;
    }
}
