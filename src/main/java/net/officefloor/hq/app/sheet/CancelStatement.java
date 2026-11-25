package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Cancels a person's last statement (stewards only): the claims it bound become live again, the statement count goes
 * down by one and the person shows the statement before it (or none); then publishes the sheet.
 */
public class CancelStatement {
    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException, StatementRefusedException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (!"steward".equals(repository.role(id, user == null ? "" : user.trim()))) {
            throw new StatementRefusedException("Only a steward may cancel a statement.");
        }
        repository.lockPerson(id, pid); // one statement taken or cancelled of a person at a time
        if (repository.statementCount(id, pid) <= 0) {
            throw new StatementRefusedException("This person has no statement to cancel.");
        }
        Sheet before = repository.find(id);
        String total = repository.statementTotal(id, pid);
        repository.cancelStatement(id, pid);
        audit.statementCancelled(id, user, repository.personName(id, pid), total);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
