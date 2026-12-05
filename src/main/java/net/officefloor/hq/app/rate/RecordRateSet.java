package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the rate just set (RATE_SET, with from= when it has a from-date and to= when it has a to-date); the rate goes on to the next step. */
public class RecordRateSet {
    public Rate record(@Parameter Rate rate, HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        java.util.List<String> fields = new java.util.ArrayList<>(
                java.util.List.of("grade=" + rate.grade(), "rate=" + rate.pct()));
        if (rate.from() != null) fields.add("from=" + rate.from());
        if (rate.to() != null) fields.add("to=" + rate.to());
        audit.record(AuditLine.of("RATE_SET", rate.sheetId(), user, fields.toArray(String[]::new)));
        return rate;
    }
}
