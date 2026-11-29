package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Puts the loaded person on hold when they are not, and takes them off it when they are. */
public class TogglePersonHold {
    public void toggle(@Val Person person, PersonRepository repository, Out<PersonResponse> response) {
        Person toggled = person.withHeld(!person.held());
        repository.hold(toggled.sheetId(), toggled.id(), toggled.held());
        response.set(PersonResponse.from(toggled));
    }
}
