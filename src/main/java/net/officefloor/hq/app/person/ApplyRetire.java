package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Retire the person from a date (blank: the sheet's today). They count as retired at once. */
public class ApplyRetire {
    public void apply(@PathVariable("personId") String personId, @Val RetireChange change,
            PersonRepository people, SheetRepository sheets, Audit audit, Out<Person> personOut)
            throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        LocalDate from = change.from() != null ? change.from()
                : sheets.find(change.sheetId()).orElseThrow().today();
        people.retire(change.sheetId(), id, from);
        audit.record("PERSON_RETIRED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " from=" + from);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
