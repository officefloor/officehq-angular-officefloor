package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/**
 * Names the patron for the person: refused when the patron is not on the sheet, is the person
 * themselves, or is already one of their patrons.
 */
public class AddPatron {
    public PatronAdded apply(@Val ValidPatron request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        Person patron = repository.find(person.sheetId(), request.patronId());
        if (patron == null) {
            throw new InvalidPersonException("The patron is not on this sheet.");
        }
        if (patron.id() == person.id()) {
            throw new InvalidPersonException("A person cannot be their own patron.");
        }
        repository.lock(person.id());
        if (!repository.addPatron(person.id(), patron.id())) {
            throw new InvalidPersonException(patron.name() + " is already a patron of " + person.name() + ".");
        }
        return new PatronAdded(repository.find(person.sheetId(), person.id()), patron);
    }
}
