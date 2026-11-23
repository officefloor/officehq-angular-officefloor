package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the statement in the audit file (once the change is written). */
public class AuditStatement {

    public void audit(@Val Statement statement, @Val Sheet sheet, @Val Person person, StatementRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("STATEMENT", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "due-total=" + statement.getDueTotal(), "claims=" + statement.getClaims());
    }
}
