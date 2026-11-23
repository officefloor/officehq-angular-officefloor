package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Change a person's name and grade. */
public class ApplyPerson {

    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository) {
        person.setName(request.name());
        person.setGrade(request.grade());
        repository.save(person);
    }
}
