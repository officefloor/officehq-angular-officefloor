package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/** Audits the approver set (APPROVER_SET name= user=); the person goes on. */
public class RecordApproverSet {
    public Person record(@Parameter Person person, @Val ValidApprover approver, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("APPROVER_SET", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "user=" + approver.user()));
        return person;
    }
}
