package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the share in the audit file (once the change is written): the claim, named like every claim
 *  line, ending with with=<holder> share=<share>. */
public class AuditClaimShared {

    public void audit(@Val Claim claim, @Val AddedShare added, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        List<String> fields = new ArrayList<>(List.of("person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (claim.getNumber() != null) {
            fields.add("number=" + claim.getNumber());
        }
        fields.add("with=" + added.name());
        fields.add("share=" + added.share().share().setScale(2).toPlainString());
        audit.change("CLAIM_SHARED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
