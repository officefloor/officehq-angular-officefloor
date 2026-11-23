package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the unretirement in the audit file (once the change is written). */
public class AuditPersonUnretired {

    public void audit(@Val Person person, @Val Sheet sheet, PersonRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_UNRETIRED", sheet.getId(), Audit.user(http),
                "name=" + person.getName(), "on=" + sheet.getToday());
    }
}
