package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.person.Watchers;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the re-settled claim in the audit file (once the change is written), named like every claim
 *  line, then its previous and new fixed figures. */
public class AuditClaimResettled {

    public void audit(@Val Claim claim, @Val Resettlement resettled, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, PersonWatchRepository watches, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        List<String> fields = new ArrayList<>(List.of("person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (claim.getNumber() != null) {
            fields.add("number=" + claim.getNumber());
        }
        fields.add("old=" + resettled.oldDue());
        fields.add("new=" + resettled.newDue());
        audit.change("CLAIM_RESETTLED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
        Watchers.notify(claim.getPersonId(), person, claim.getNumber(),
                sheet, watches, audit, Audit.user(http));
    }
}
