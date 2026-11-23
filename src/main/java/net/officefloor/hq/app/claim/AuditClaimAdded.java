package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the added claim in the audit file (once the change is written), then LATE_ENTRY when it
 *  was added while its period was soft-closed. */
public class AuditClaimAdded {

    public void audit(@Val ClaimInput input, @Val Sheet sheet, @Val Person person, ClaimRepository repository,
            net.officefloor.hq.app.period.PeriodRepository periods, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("CLAIM_ADDED", sheet.getId(), Audit.user(http), "person=" + person.getName(),
                "amount=" + input.amount().setScale(2).toPlainString(), "date=" + input.dateOn(sheet)
                + (input.ref() == null ? "" : " ref=" + input.ref())
                + (input.tags() == null ? "" : " tags=" + input.tags()));
        if (ClosedPeriods.isLateEntry(periods, sheet.getId(), ClosedPeriods.dueByFor(person, sheet, input.dateOn(sheet)))) {
            // added while its period was soft-closed: named as the claim is
            audit.change("LATE_ENTRY", sheet.getId(), Audit.user(http), "person=" + person.getName(),
                    "amount=" + input.amount().setScale(2).toPlainString(), "date=" + input.dateOn(sheet));
        }
    }
}
