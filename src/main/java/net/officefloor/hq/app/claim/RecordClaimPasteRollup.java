package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** After the paste's own audit lines, audits the figures it moved (ROLLUP, TOTALS); the count goes on. */
public class RecordClaimPasteRollup {
    public ClaimPasteResponse record(@Parameter ClaimPasteResponse passed, @Val Figures before,
            @PathVariable("sheetId") String sheetId, HttpServletRequest request, Rollup rollup) {
        rollup.record(sheetId.trim(), AuditLine.user(request), before);
        return passed;
    }
}
