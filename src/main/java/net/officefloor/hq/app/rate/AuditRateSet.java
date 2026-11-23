package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the rate set in the audit file (once the change is written). */
public class AuditRateSet {

    public void audit(@Val RateInput input, @Val Sheet sheet, RateRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        List<String> fields = new ArrayList<>(List.of("grade=" + input.grade(), "rate=" + input.pct().toPlainString()));
        if (input.from() != null) {
            fields.add("from=" + input.from());
        }
        if (input.to() != null) {
            fields.add("to=" + input.to());
        }
        audit.change("RATE_SET", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
