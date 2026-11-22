package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Give the person an alias. Refused when the alias equals, as names are compared, any name or alias on the sheet.
 */
public class ApplyAlias {
    public void apply(@PathVariable("personId") String personId, @Val AliasChange change,
            PersonRepository people, NameTree tree, Audit audit, Out<Person> personOut)
            throws PersonNotFoundException, InvalidPersonException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (people.nameTaken(change.sheetId(), change.alias(), PersonRepository.NO_PERSON)
                || people.aliasTaken(change.sheetId(), change.alias())) {
            throw new InvalidPersonException("The name " + change.alias() + " is already on this sheet");
        }
        if (tree.taken(change.sheetId(), change.alias())) {
            throw new InvalidPersonException("The name " + change.alias() + " is already used on a sheet of this sheet's tree");
        }
        people.addAlias(change.sheetId(), person.id(), change.alias());
        audit.record("PERSON_ALIAS_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " alias=" + change.alias());
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
