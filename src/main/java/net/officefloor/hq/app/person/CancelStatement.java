package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Cancel a person's last statement, by a steward only: the claims it bound are live again (a figure
 * bound by a statement before it is not restored), the statement count goes down by one and the person
 * shows the statement before it (or none). Refused for anyone else, or a person with no statement;
 * a refused cancel writes nothing.
 */
public class CancelStatement {
    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody StatementRequest request, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward may cancel a statement.");
        if (person.statementCount() <= 0)
            throw new InvalidSheetException(person.name() + " has no statement to cancel.");

        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        claims.unbindPerson(id, pid);
        people.cancelStatement(id, pid);
        audit.record("STATEMENT_CANCELLED sheet=" + id + " by=" + by + " name=" + person.name()
                + " due-total=" + (person.statedTotal() == null ? "n/a" : person.statedTotal()));
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }
}
