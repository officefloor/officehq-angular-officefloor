package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;

/** Writes a claim's audit record: person=, amount= (as the screen shows it) date= (yyyy-mm-dd) when it has one, number=, then any extra fields. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    /** CLAIM_ADDED for a claim just added: its fields, then ref= when it has a reference. */
    static void recordAdded(Audit audit, Claim claim, String user, PersonRepository people) {
        if (claim.ref() == null) {
            record(audit, "CLAIM_ADDED", claim, user, people);
        } else {
            record(audit, "CLAIM_ADDED", claim, user, people, "ref=" + claim.ref());
        }
    }

    static void record(Audit audit, String event, Claim claim, String user, PersonRepository people,
            String... extra) {
        Person person = people.find(claim.sheetId(), claim.personId());
        ClaimResponse shown = ClaimResponse.from(claim);
        String personField = "person=" + (person == null ? "" : person.name());
        String amount = "amount=" + shown.amount();
        String date = "date=" + shown.date();
        List<String> fields = new ArrayList<>(List.of(personField, amount, date));
        if (claim.number() != null) {
            fields.add("number=" + claim.number());
        }
        fields.addAll(List.of(extra));
        audit.record(AuditLine.of(event, claim.sheetId(), user, fields.toArray(String[]::new)));
    }
}
