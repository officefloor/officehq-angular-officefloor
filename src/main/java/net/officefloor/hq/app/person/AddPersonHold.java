package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Adds the checked hold to the loaded person, keeping their other holds. */
public class AddPersonHold {
    public void hold(@Val ValidHold request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response) {
        PersonHold hold = new PersonHold(request.from(), request.to());
        repository.addHold(person.sheetId(), person.id(), hold, request.user());
        List<PersonHold> holds = new ArrayList<>(person.holds());
        holds.add(hold);
        response.set(PersonResponse.from(person.withHolds(holds)));
    }
}
