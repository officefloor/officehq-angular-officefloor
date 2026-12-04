package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the person as it is after an edit (PERSON_EDITED); the person goes on to the next step. */
public class RecordPersonEdited {
    public Person record(@Parameter Person person,
            HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_EDITED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "grade=" + person.grade()));
        return person;
    }
}
