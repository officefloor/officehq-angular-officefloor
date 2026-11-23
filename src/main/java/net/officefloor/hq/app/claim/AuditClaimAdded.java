package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the added claim in the audit file (once the change is written). */
public class AuditClaimAdded {

    public void audit(@Val ClaimInput input, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("CLAIM_ADDED", sheet.getId(), Audit.user(http), "person=" + person.getName(),
                "amount=" + input.amount().setScale(2).toPlainString(), "date=" + input.dateOn(sheet));
    }
}
