package net.officefloor.hq.app.rollup;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.holiday.Holiday;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** After the change's own audit lines, audits the figures it moved (ROLLUP, TOTALS); the holiday goes on. */
public class RecordHolidayRollup {
    public Holiday record(@Parameter Holiday passed, @Val Figures before, @PathVariable("sheetId") String sheetId,
            HttpServletRequest request, Rollup rollup) {
        rollup.record(sheetId.trim(), AuditLine.user(request), before);
        return passed;
    }
}
