package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the hold (PERSON_HELD name=) or its release (PERSON_RELEASED name=); the person goes on. */
public class RecordPersonHold {
    public Person record(@Parameter Person person, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of(person.held() ? "PERSON_HELD" : "PERSON_RELEASED", person.sheetId(),
                AuditLine.user(request), "name=" + person.name()));
        return person;
    }
}
