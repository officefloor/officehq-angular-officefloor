package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Puts the person on hold, or takes them off it when already held; the person as now stored goes on. */
public class TogglePersonHold {
    public Person apply(@Val Person person, PersonRepository repository) {
        repository.setHeld(person.id(), !person.held());
        return repository.find(person.sheetId(), person.id());
    }
}
