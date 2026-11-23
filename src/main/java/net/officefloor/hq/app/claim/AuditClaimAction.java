package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the claim's status change in the audit file (once the change is written). */
public class AuditClaimAction {

    public void audit(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        audit.change(action.event(), sheet.getId(), Audit.user(http), "person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate());
    }
}
