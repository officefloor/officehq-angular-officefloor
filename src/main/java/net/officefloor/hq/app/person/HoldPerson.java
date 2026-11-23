package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Put the person on hold or take them off it; asking for the state they are already in is refused. */
public class HoldPerson {

    public void hold(@Val HoldInput input, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        if (person.isHeld() == input.hold()) {
            throw new InvalidPersonException(person.isHeld() ? person.getName() + " is already on hold."
                    : person.getName() + " is not on hold.");
        }
        person.setHeld(input.hold());
        repository.save(person);
    }
}
