package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Record CLAIM_HELD or CLAIM_RELEASED in the audit file (once the change is written), named like every claim line. */
public class AuditClaimHeld {

    public void audit(@Parameter Boolean held, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        List<String> fields = new ArrayList<>(List.of("person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (claim.getNumber() != null) {
            fields.add("number=" + claim.getNumber());
        }
        audit.change(Boolean.TRUE.equals(held) ? "CLAIM_HELD" : "CLAIM_RELEASED", sheet.getId(), Audit.user(http),
                fields.toArray(String[]::new));
    }
}
