package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the rate withdrawn in the audit file (once the change is written). */
public class AuditRateWithdrawn {

    public void audit(@Val RateWithdrawal withdrawal, @Val Sheet sheet, RateRepository repository,
            RateVersionRepository versions, Audit audit, HttpServletRequest http) {
        versions.flush();
        repository.flush(); // a refused write fails here, before anything is audited
        List<String> fields = new ArrayList<>(List.of("grade=" + withdrawal.grade()));
        if (withdrawal.from() != null) {
            fields.add("from=" + withdrawal.from());
        }
        audit.change("RATE_WITHDRAWN", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
