package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the period added in the audit file (once the change is written). */
public class AuditPeriodAdded {

    public void audit(@Val PeriodInput input, @Val Sheet sheet, PeriodRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of("period=" + input.name(),
                "from=" + input.from(), "to=" + input.to()));
        if (input.cap() != null) {
            fields.add("cap=" + input.cap());
        }
        audit.change("PERIOD_ADDED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
