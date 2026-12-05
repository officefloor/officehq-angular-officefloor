package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the statement (STATEMENT name= due-total= claims=, then asof= when taken as of a date); the person as they now are goes on. */
public class RecordStatement {
    public Person record(@Parameter Statement statement, HttpServletRequest request, Audit audit) {
        Person p = statement.person();
        audit.record(AuditLine.of("STATEMENT", p.sheetId(), AuditLine.user(request), "name=" + p.name(),
                "due-total=" + (statement.dueTotalCents() == null ? "n/a" : Claim.money(statement.dueTotalCents())),
                "claims=" + statement.claims(), statement.asOf() == null ? null : "asof=" + statement.asOf()));
        return p;
    }
}
