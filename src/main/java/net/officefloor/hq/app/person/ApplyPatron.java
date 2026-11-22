package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Name another person on the sheet as the person's patron. Refused for the person themselves, for
 * someone not on the sheet, and for someone already their patron.
 */
public class ApplyPatron {
    public void apply(@PathVariable("personId") String personId, @Val PatronChange change,
            PersonRepository people, Audit audit, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id = parse(personId);
        if (id < 0) throw new PersonNotFoundException(personId);
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        long patronId = parse(change.patronId());
        Person patron = patronId < 0 ? null : people.find(change.sheetId(), patronId).orElse(null);
        if (patron == null) {
            throw new InvalidPersonException("The patron is not on the sheet");
        }
        if (patron.id() == person.id()) {
            throw new InvalidPersonException(person.name() + " cannot be their own patron");
        }
        if (!people.addPatron(person.id(), patron.id())) {
            throw new InvalidPersonException(patron.name() + " is already a patron of " + person.name());
        }
        audit.record("PATRON_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " patron=" + patron.name());
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }

    private static long parse(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
