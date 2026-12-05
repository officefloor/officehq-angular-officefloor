package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the period just added (PERIOD_ADDED, with cap=<n> at the end when it has a cap); the period goes on to the next step. */
public class RecordPeriodAdded {
    public Period record(@Parameter Period period, HttpServletRequest request, Audit audit) {
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of(
                "period=" + period.name(), "from=" + period.from(), "to=" + period.to()));
        if (period.cap() != null) fields.add("cap=" + period.cap());
        audit.record(AuditLine.of("PERIOD_ADDED", period.sheetId(), AuditLine.user(request),
                fields.toArray(String[]::new)));
        return period;
    }
}
