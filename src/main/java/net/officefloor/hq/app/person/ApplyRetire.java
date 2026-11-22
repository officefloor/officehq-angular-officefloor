package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Retire the person from a date (blank: the sheet's today). They count as retired at once; from the day the date is reached their open claims leave the live totals. */
public class ApplyRetire {
    public void apply(@PathVariable("personId") String personId, @Val RetireChange change,
            PersonRepository people, SheetRepository sheets, Audit audit, Rollup rollup, Out<Person> personOut)
            throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        retire(change, person, people, sheets, audit, rollup);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }

    /** Retire the person from the change's date (null: the sheet's today), with its PERSON_RETIRED and rollup lines. */
    static void retire(RetireChange change, Person person, PersonRepository people, SheetRepository sheets, Audit audit,
            Rollup rollup) {
        LocalDate from = change.from() != null ? change.from()
                : sheets.find(change.sheetId()).orElseThrow().today();
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        people.retire(change.sheetId(), person.id(), from);
        audit.record("PERSON_RETIRED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " from=" + from);
        rollup.record(change.sheetId(), change.user(), before); // reaching a retirement date moves figures
    }
}
