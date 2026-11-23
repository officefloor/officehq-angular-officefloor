package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the rate set in the audit file (once the change is written). */
public class AuditRateSet {

    public void audit(@Val RateInput input, @Val Sheet sheet, RateRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        RateRules.record(input, sheet, audit, Audit.user(http));
    }
}
