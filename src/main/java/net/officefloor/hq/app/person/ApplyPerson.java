package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Change a person's name and grade, refusing a name another person on the sheet already has. */
public class ApplyPerson {

    static final String NAME_IN_USE = "That name is already in use on this sheet.";

    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        boolean taken = repository.findBySheetIdAndNameKey(person.getSheetId(), Person.nameKey(request.name()))
                .filter(other -> !other.getId().equals(person.getId()))
                .isPresent();
        if (taken) {
            throw new InvalidPersonException(NAME_IN_USE);
        }
        person.setName(request.name());
        person.setGrade(request.grade());
        repository.save(person);
    }
}
