package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the patron named (PATRON_ADDED name= patron=); the person goes on. */
public class RecordPatronAdded {
    public Person record(@Parameter PatronAdded added, HttpServletRequest request, Audit audit) {
        Person person = added.person();
        audit.record(AuditLine.of("PATRON_ADDED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "patron=" + added.patron().name()));
        return person;
    }
}
