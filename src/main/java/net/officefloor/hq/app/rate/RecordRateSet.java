package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the rate just set (RATE_SET, with from= when it has a from-date); the rate goes on to the next step. */
public class RecordRateSet {
    public Rate record(@Parameter Rate rate, HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        String line = rate.from() == null
                ? AuditLine.of("RATE_SET", rate.sheetId(), user, "grade=" + rate.grade(), "rate=" + rate.pct())
                : AuditLine.of("RATE_SET", rate.sheetId(), user, "grade=" + rate.grade(), "rate=" + rate.pct(),
                        "from=" + rate.from());
        audit.record(line);
        return rate;
    }
}
