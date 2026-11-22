package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Swap the person with the one above or below them in the list; the top cannot move up nor the bottom down. */
public class ApplyMove {
    public void apply(@PathVariable("personId") String personId, @Val MoveChange change, PersonRepository people,
            Audit audit, Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        int position = people.move(change.sheetId(), id, change.up());
        if (position < 0) {
            throw new InvalidPersonException(change.up() ? person.name() + " is already at the top of the list"
                    : person.name() + " is already at the bottom of the list");
        }
        audit.record("PERSON_MOVED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " position=" + position);
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
