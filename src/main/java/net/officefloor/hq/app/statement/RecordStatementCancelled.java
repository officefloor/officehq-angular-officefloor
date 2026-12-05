package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the cancellation (STATEMENT_CANCELLED name= due-total=); the person as they now are goes on. */
public class RecordStatementCancelled {
    public Person record(@Parameter CancelledStatement cancelled, HttpServletRequest request, Audit audit) {
        Person p = cancelled.person();
        audit.record(AuditLine.of("STATEMENT_CANCELLED", p.sheetId(), AuditLine.user(request), "name=" + p.name(),
                "due-total=" + (cancelled.dueTotalCents() == null ? "n/a" : Claim.money(cancelled.dueTotalCents()))));
        return p;
    }
}
