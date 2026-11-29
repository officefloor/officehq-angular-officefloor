package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Names the patron for the loaded person: refused when the patron is not on the sheet, is the person
 * themselves, or is already one of their patrons.
 */
public class AddPatron {
    public void add(@Val ValidPatron request, @Val Person person, PersonRepository repository,
            Out<PatronsResponse> response) throws InvalidPersonException {
        Person patron = repository.find(request.sheetId(), request.patronId())
                .orElseThrow(() -> new InvalidPersonException("That patron is not on this sheet."));
        if (patron.id() == person.id()) {
            throw new InvalidPersonException("A person cannot be their own patron.");
        }
        if (repository.patronIds(request.sheetId(), person.id()).contains(patron.id())) {
            throw new InvalidPersonException(patron.name() + " is already a patron of " + person.name() + ".");
        }
        repository.addPatron(request.sheetId(), person.id(), patron.id(), request.user());
        response.set(new PatronsResponse(person.id(), person.name(), patron.name(),
                repository.patronIds(request.sheetId(), person.id())));
    }
}
