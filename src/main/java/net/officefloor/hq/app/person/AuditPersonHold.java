package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the hold (PERSON_HELD) or release (PERSON_RELEASED) in the audit file, once written. */
public class AuditPersonHold {

    public void audit(@Val Person person, @Val Sheet sheet, PersonRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change(person.isHeld() ? "PERSON_HELD" : "PERSON_RELEASED", sheet.getId(), Audit.user(http),
                "name=" + person.getName());
    }
}
