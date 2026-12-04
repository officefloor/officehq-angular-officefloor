package net.officefloor.hq.app.rollup;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** After the change's own audit lines, audits the figures it moved (ROLLUP, TOTALS); the person goes on. */
public class RecordPersonRollup {
    public Person record(@Parameter Person passed, @Val Figures before, @PathVariable("sheetId") String sheetId,
            HttpServletRequest request, Rollup rollup) {
        rollup.record(sheetId.trim(), AuditLine.user(request), before);
        return passed;
    }
}
