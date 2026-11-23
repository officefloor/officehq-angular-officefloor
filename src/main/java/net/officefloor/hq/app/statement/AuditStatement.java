package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the statement in the audit file (once the change is written). */
public class AuditStatement {

    public void audit(@Val Statement statement, @Val StatementAsOf asOf, @Val Sheet sheet, @Val Person person, StatementRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        String name = "name=" + person.getName();
        String due = "due-total=" + statement.getDueTotal();
        String counted = "claims=" + statement.getClaims();
        if (asOf.date() == null) {
            audit.change("STATEMENT", sheet.getId(), Audit.user(http), name, due, counted);
        } else {
            audit.change("STATEMENT", sheet.getId(), Audit.user(http), name, due, counted, "asof=" + asOf.date());
        }
    }
}
