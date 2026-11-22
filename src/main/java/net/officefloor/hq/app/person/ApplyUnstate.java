package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Cancel the person's last statement: the claims it bound are live again (a figure bound by a statement before it is
 * not restored), the statement count goes down by one and the row shows the statement before it (or none).
 * Refused when the person has no statement.
 */
public class ApplyUnstate {
    public void apply(@PathVariable("personId") String personId, @Val StatementChange change,
            PersonRepository people, ClaimRepository claims, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (person.statementCount() <= 0) {
            throw new InvalidPersonException(person.name() + " has no statement to cancel");
        }
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        for (Claim c : claims.listForPerson(change.sheetId(), id)) {
            if (c.stated()) {
                claims.unbind(change.sheetId(), c.id());
            }
        }
        people.cancelStatement(change.sheetId(), id, person.statementCount());
        audit.record("STATEMENT_CANCELLED sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " due-total=" + (person.statedTotal() == null ? "n/a" : person.statedTotal().setScale(2).toPlainString()));
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
