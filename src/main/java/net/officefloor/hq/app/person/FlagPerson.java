package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Stores the checked flag on the loaded person (replacing any earlier one) and records it in the audit file. */
public class FlagPerson {
    public void flag(@Val ValidFlag request, @Val Person person, PersonRepository repository, Audit audit,
            Out<PersonResponse> response) {
        repository.flag(person.sheetId(), person.id(), request.reason(), request.until(), request.user());
        audit.record("PERSON_FLAGGED sheet=" + person.sheetId() + " by=" + request.user() + " name=" + person.name()
                + " reason=" + request.reason() + " until=" + request.until());
        response.set(PersonResponse.from(person).withFlag(new PersonFlag(person.id(), request.reason(), request.until())));
    }
}
