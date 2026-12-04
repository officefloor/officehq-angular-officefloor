package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the rate just set (RATE_SET); the rate goes on to the next step. */
public class RecordRateSet {
    public Rate record(@Parameter Rate rate, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("RATE_SET", rate.sheetId(), AuditLine.user(request),
                "grade=" + rate.grade(), "rate=" + rate.pct()));
        return rate;
    }
}
