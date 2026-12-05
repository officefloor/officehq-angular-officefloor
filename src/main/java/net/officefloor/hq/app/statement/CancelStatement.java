package net.officefloor.hq.app.statement;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Cancels the person's last statement (a steward only; refused when they have none): every claim it bound is
 * live again (a figure bound by an earlier statement is not restored), the count goes down by one and the
 * person shows the statement before it, or none.
 */
public class CancelStatement {
    public CancelledStatement apply(@Val Person loaded, HttpServletRequest request, PersonRepository people,
            ClaimRepository claims, SettingsRepository settings) throws StatementRefusedException {
        if (!"steward".equals(settings.role(loaded.sheetId(), AuditLine.user(request)))) {
            throw new StatementRefusedException("Only a steward can cancel a statement.");
        }
        people.lock(loaded.id());
        Person person = people.find(loaded.sheetId(), loaded.id());
        if (person.statementCount() <= 0) {
            throw new StatementRefusedException(person.name() + " has no statement to cancel.");
        }
        Long cancelled = person.statedTotalCents();
        for (Claim c : claims.listForPerson(person.sheetId(), person.id())) {
            if (c.stated()) claims.setStated(c.id(), false, null);
        }
        people.cancelStatement(person.id());
        return new CancelledStatement(people.find(person.sheetId(), person.id()), cancelled);
    }
}
