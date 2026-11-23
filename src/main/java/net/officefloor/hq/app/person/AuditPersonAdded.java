package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the added person in the audit file (once the change is written). */
public class AuditPersonAdded {

    public void audit(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        if (request.termDays() == null) {
            audit.change("PERSON_ADDED", sheet.getId(), Audit.user(http),
                    "name=" + request.name(), "grade=" + request.grade());
        } else {
            audit.change("PERSON_ADDED", sheet.getId(), Audit.user(http),
                    "name=" + request.name(), "grade=" + request.grade(), "terms=" + request.termDays());
        }
    }
}
