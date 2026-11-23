package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the hold (PERSON_HELD with its from-date) in the audit file, once written. */
public class AuditPersonHold {

    public void audit(@Val Person person, @Val PersonHold hold, @Val Sheet sheet, PersonRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_HELD", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "from=" + hold.getFrom());
    }
}
