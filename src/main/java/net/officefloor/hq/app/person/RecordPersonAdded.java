package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import jakarta.servlet.http.HttpServletRequest;

/** Audits the person just added (PERSON_ADDED); the person goes on to the next step. */
public class RecordPersonAdded {
    public Person record(@Parameter Person person,
            HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_ADDED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "grade=" + person.grade(), person.terms() == null ? null : "terms=" + person.terms(),
                person.contact() == null ? null : "contact=" + person.contact()));
        return person;
    }
}
