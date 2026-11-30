package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Cancel a person's last statement (a steward only): the claims it bound are live again (a figure a statement
 * before it bound is not restored), the statement count goes down by one and the person shows the statement
 * before it, or none. A person with no statement is refused.
 */
public class CancelStatement {
    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val StatementRequest request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            SettingsRepository settings, Audit audit, Rollup rollup, Out<StatementResponse> statement)
            throws SheetNotFoundException, PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, request.user()))) {
            throw new InvalidPersonException("Only a steward can cancel a statement.");
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse person = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        if (person.statementCount() <= 0) {
            throw new InvalidPersonException(person.name() + " has no statement to cancel.");
        }
        Rollup.Snapshot before = rollup.take(id);
        // each statement binds every claim of the person afresh, so the claims bound now are those the last
        // statement bound
        List<ClaimResponse> mine = claims.listOf(id, pid);
        for (ClaimResponse c : mine) {
            if (c.stated()) {
                claims.bind(id, c.id(), false, null);
            }
        }
        people.cancelStatement(id, pid);
        audit.change("STATEMENT_CANCELLED", id, request.user(), "name=" + person.name(),
                "due-total=" + (person.statedTotal() == null ? "n/a" : person.statedTotal()));
        rollup.record(id, request.user(), before);
        statement.set(new StatementResponse(people.find(id, pid).orElseThrow(), claims.listOf(id, pid)));
    }
}
