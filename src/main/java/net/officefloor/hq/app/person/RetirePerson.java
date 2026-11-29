package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Retires the loaded person from the checked date; they count as retired at once. */
public class RetirePerson {
    public void retire(@Val ValidRetire request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) {
        repository.retire(person.sheetId(), person.id(), request.from());
        Person retired = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                person.statementCount(), person.statedTotal(), person.statementDate(), request.from(), person.holds(), person.grades(), person.terms(), person.contact(), person.retirements(), person.tags(), person.termsNow());
        response.set(PersonResponse.from(retired));
    }
}
