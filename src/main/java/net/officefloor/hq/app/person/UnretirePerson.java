package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Unretires the loaded person on the sheet's today: they are no longer retired, and the retirement is
 * kept as a past one. Anyone not retired is refused.
 */
public class UnretirePerson {
    public void unretire(@Val ValidUnretire request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) throws InvalidPersonException {
        if (!person.retired()) {
            throw new InvalidPersonException(person.name() + " is not retired.");
        }
        repository.unretire(person.sheetId(), person.id(), person.retiredFrom(), request.on());
        List<PersonRetirement> past = new ArrayList<>(person.retirements());
        past.add(new PersonRetirement(person.retiredFrom(), request.on()));
        Person unretired = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                person.statementCount(), person.statedTotal(), person.statementDate(), null, person.holds(),
                person.grades(), person.terms(), person.contact(), List.copyOf(past), person.tags(), person.termsNow());
        response.set(PersonResponse.from(unretired));
    }
}
