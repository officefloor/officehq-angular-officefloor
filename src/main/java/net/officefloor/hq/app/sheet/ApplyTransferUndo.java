package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undoes the transfer that brought a person to this sheet (a steward only, on the same sheet-today they arrived, and
 * only for a person who arrived by transfer): the person is transferred back to the sheet they came from by exactly
 * the transfer rules and lines (see {@link ApplyTransfer}), then this sheet writes PERSON_TRANSFER_UNDONE followed by
 * its rollup lines over the whole undo, and publishes this sheet.
 */
public class ApplyTransferUndo {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPersonException("Only a steward may undo a transfer");
        }
        String origin = repository.originSheet(id, pid);
        LocalDate arrived = repository.transferredOn(id, pid);
        if (origin == null || arrived == null) {
            throw new InvalidPersonException("This person did not arrive by transfer");
        }
        if (!arrived.equals(repository.today(id))) {
            throw new InvalidPersonException("A transfer can only be undone on the day the person arrived");
        }
        String name = repository.personName(id, pid);
        Sheet before = repository.find(id);
        Sheet after = PersonTransfer.transfer(repository, audit, id, pid, origin, user);
        audit.personTransferUndone(id, user, name, origin);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
