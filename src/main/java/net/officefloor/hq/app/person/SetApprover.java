package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Stores the checked approver on the loaded person (replacing any earlier one) and records it in the audit file. */
public class SetApprover {
    public void set(@Val ValidApprover request, @Val Person person, PersonRepository repository, Audit audit,
            Out<PersonResponse> response) {
        repository.setApprover(person.sheetId(), person.id(), request.approver(), request.user());
        audit.record("APPROVER_SET sheet=" + person.sheetId() + " by=" + request.user() + " name=" + person.name()
                + " user=" + request.approver());
        response.set(PersonResponse.from(person).withApprover(request.approver()));
    }
}
