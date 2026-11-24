package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the approver (APPROVER_SET with the person's name and the user) in the audit file, once written. */
public class AuditApproverSet {

    public void audit(@Val Person person, @Val ApproverInput input, @Val Sheet sheet, PersonRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("APPROVER_SET", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "user=" + input.user());
    }
}
