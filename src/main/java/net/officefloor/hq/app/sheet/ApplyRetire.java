package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Retires a person of the sheet from the validated date (blank: the sheet's today) and publishes the sheet. From the
 * day the date is reached their OPEN and PENDING claims not bound by a statement leave every live total.
 */
public class ApplyRetire {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidRetire retire, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid);
        Sheet before = repository.find(id);
        LocalDate from = retire.from() == null ? today : retire.from();
        repository.retirePerson(id, pid, from);
        audit.personRetired(id, user, repository.personName(id, pid), from);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
