package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;

/** Writes a claim's audit record: person=, amount= (as the screen shows it) and date= (yyyy-mm-dd). */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static void record(Audit audit, String event, Claim claim, String user, PersonRepository people) {
        Person person = people.find(claim.sheetId(), claim.personId());
        ClaimResponse shown = ClaimResponse.from(claim);
        audit.record(AuditLine.of(event, claim.sheetId(), user,
                "person=" + (person == null ? "" : person.name()),
                "amount=" + shown.amount(), "date=" + shown.date()));
    }
}
