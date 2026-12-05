package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the unretirement (PERSON_UNRETIRED name= on=); the person goes on to the next step. */
public class RecordPersonUnretired {
    public Person record(@Parameter Person person, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("PERSON_UNRETIRED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "on=" + sheet.todayDate()));
        return person;
    }
}
