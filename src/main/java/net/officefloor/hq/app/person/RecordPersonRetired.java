package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the retirement (PERSON_RETIRED name= from=); the person goes on to the next step. */
public class RecordPersonRetired {
    public Person record(@Parameter Person person, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_RETIRED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "from=" + person.retiredFrom()));
        return person;
    }
}
