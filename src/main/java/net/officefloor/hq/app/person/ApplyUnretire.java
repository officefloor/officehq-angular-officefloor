package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Unretire a retired person on the sheet's today: they are no longer retired, and their retirement is kept as a past
 * retirement from its date to today. Anyone not retired is refused.
 */
public class ApplyUnretire {
    public void apply(@PathVariable("personId") String personId, @Val UnretireChange change,
            PersonRepository people, SheetRepository sheets, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (!person.retired()) {
            throw new InvalidPersonException(person.name() + " is not retired");
        }
        LocalDate on = sheets.find(change.sheetId()).orElseThrow().today();
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        people.unretire(change.sheetId(), id, person.retiredFrom(), on);
        audit.record("PERSON_UNRETIRED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " on=" + on);
        rollup.record(change.sheetId(), change.user(), before); // their claims return to the live figures
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
