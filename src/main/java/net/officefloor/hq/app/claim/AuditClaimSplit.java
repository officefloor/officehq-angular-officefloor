package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the split in the audit file (once the change is written): the original claim, named like
 *  every claim line with its remaining amount, ending with the new claim's number; then the new
 *  claim's opening. */
public class AuditClaimSplit {

    public void audit(@Val Claim claim, @Val SplitClaim split, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        record(claim, split, sheet, people, audit, Audit.user(http));
    }

    /** Write the split's lines, by {@code user}. */
    static void record(Claim claim, SplitClaim split, Sheet sheet, PersonRepository people, Audit audit, String user) {
        record(claim, split, split.claim().getNumber(), sheet, people, audit, user);
    }

    /** Write the split's lines, by {@code user}, the new claim taken as numbered {@code into} (null when
     *  none) at the split — a part-settle numbers it afterwards, on its settle. */
    static void record(Claim claim, SplitClaim split, String into, Sheet sheet, PersonRepository people, Audit audit,
            String user) {
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        List<String> fields = new ArrayList<>(List.of("person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (claim.getNumber() != null) {
            fields.add("number=" + claim.getNumber());
        }
        fields.add("into=" + (into == null ? "" : into));
        audit.change("CLAIM_SPLIT", sheet.getId(), user, fields.toArray(String[]::new));
        AuditClaimAction.record(ClaimAction.OPEN, split.claim(), new ClaimNumber(into),
                new ClaimReason(""), sheet, people, audit, user);
    }
}
