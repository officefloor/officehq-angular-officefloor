package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the period just closed (PERIOD_CLOSED) with its fixed due-total; the period goes on. */
public class RecordPeriodClosed {
    public Period record(@Parameter Period period, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERIOD_CLOSED", period.sheetId(), AuditLine.user(request),
                "period=" + period.name(), "total=" + Claim.money(period.closedTotalCents())));
        return period;
    }
}
