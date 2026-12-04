package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;

/** Writes a claim's audit record: person=, amount= (as the screen shows it) date= (yyyy-mm-dd) and, when it has one, number=. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static void record(Audit audit, String event, Claim claim, String user, PersonRepository people) {
        Person person = people.find(claim.sheetId(), claim.personId());
        ClaimResponse shown = ClaimResponse.from(claim);
        String personField = "person=" + (person == null ? "" : person.name());
        String amount = "amount=" + shown.amount();
        String date = "date=" + shown.date();
        audit.record(claim.number() == null
                ? AuditLine.of(event, claim.sheetId(), user, personField, amount, date)
                : AuditLine.of(event, claim.sheetId(), user, personField, amount, date, "number=" + claim.number()));
    }
}
