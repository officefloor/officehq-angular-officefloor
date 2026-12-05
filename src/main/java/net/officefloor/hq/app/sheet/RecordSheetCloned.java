package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.section.clazz.Parameter;

/**
 * Audits the clone: SHEET_CLONE_MADE to= on this sheet; on the clone SHEET_CLONED from= then a ROLLUP line for
 * every person (in list order) and its TOTALS.
 */
public class RecordSheetCloned {
    public SheetCloned record(@Parameter SheetCloned cloned, HttpServletRequest request, Audit audit,
            Rollup rollup) {
        String user = AuditLine.user(request);
        String to = cloned.toSheetId();
        audit.record(AuditLine.of("SHEET_CLONE_MADE", cloned.fromSheetId(), user, "to=" + to));
        audit.record(AuditLine.of("SHEET_CLONED", to, user, "from=" + cloned.fromSheetId()));
        Figures figures = rollup.figures(to);
        for (Map.Entry<Long, Figures.PersonFigures> e : figures.people().entrySet()) {
            Figures.PersonFigures p = e.getValue();
            audit.record(AuditLine.of("ROLLUP", to, user, "person=" + p.name(),
                    "claimed=" + Claim.money(p.claimed()),
                    "due-total=" + (p.due() == null ? "n/a" : Claim.money(p.due())),
                    "overdue-total=" + Claim.money(p.overdue())));
        }
        audit.record(AuditLine.of("TOTALS", to, user, "claimed-total=" + Claim.money(figures.claimedTotal()),
                "due-total=" + Claim.money(figures.dueTotal()),
                "overdue-total=" + Claim.money(figures.overdueTotal())));
        return cloned;
    }
}
