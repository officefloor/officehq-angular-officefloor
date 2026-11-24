package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/** Set the person's approver, replacing any (blank: none). */
public class SetApprover {

    public void set(@Val ApproverInput input, @Val Person person, PersonRepository repository) {
        person.setApprover(input.user());
        repository.save(person);
    }
}
