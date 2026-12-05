package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Sets the person's approver, replacing any they had ("" clears it); the person goes on. */
public class SetApprover {
    public Person apply(@Val ValidApprover request, @Val Person person, PersonRepository repository) {
        repository.setApprover(person.id(), request.user().isEmpty() ? null : request.user());
        return person;
    }
}
