package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the edited claim in the audit file (once the change is written). */
public class AuditClaimEdited {

    public void audit(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository, PersonRepository people,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        String fields = "person=" + person + " amount=" + claim.getAmount().setScale(2).toPlainString()
                + " date=" + claim.getDate() + (claim.getNumber() == null ? "" : " number=" + claim.getNumber());
        audit.change("CLAIM_EDITED", sheet.getId(), Audit.user(http), fields);
    }
}
