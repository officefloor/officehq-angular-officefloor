package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the hold (PERSON_HELD name= from=); the person goes on. */
public class RecordPersonHold {
    public Person record(@Parameter Person person, @Val Hold hold, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_HELD", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "from=" + hold.from()));
        return person;
    }
}
