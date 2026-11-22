package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Name the user as the person's approver, replacing any they had. */
public class ApplyApprover {
    public void apply(@PathVariable("personId") String personId, @Val ApproverChange change, PersonRepository people,
            Audit audit, Out<Person> personOut) throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person person = people.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        people.setApprover(id, change.approver().isEmpty() ? null : change.approver());
        audit.record("APPROVER_SET sheet=" + change.sheetId() + " by=" + change.user() + " name=" + person.name()
                + " user=" + change.approver());
        personOut.set(people.find(change.sheetId(), id).orElseThrow());
    }
}
