package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the flag (PERSON_FLAGGED name= reason= until=); the person goes on. */
public class RecordPersonFlagged {
    public Person record(@Parameter Person person, @Val PersonFlag flag, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_FLAGGED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "reason=" + flag.reason(), "until=" + flag.until()));
        return person;
    }
}
