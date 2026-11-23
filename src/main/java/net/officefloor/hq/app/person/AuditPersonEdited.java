package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the edited person in the audit file (once the change is written). */
public class AuditPersonEdited {

    public void audit(@Val Person person, @Val Sheet sheet, PersonRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_EDITED", sheet.getId(), Audit.user(http),
                "name=" + person.getName(), "grade=" + person.gradeOn(sheet.getToday()));
    }
}
