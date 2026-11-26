package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Unretires a retired person of the sheet on the sheet's today and publishes the sheet: they are no longer retired,
 * and the retirement is kept as a past one from its date to today. Refused for a person not retired.
 */
public class ApplyUnretire {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockPerson(id, pid);
        if (repository.retiredFrom(id, pid) == null) {
            throw new InvalidPersonException("This person is not retired");
        }
        Sheet before = repository.find(id);
        repository.unretirePerson(id, pid, today);
        audit.personUnretired(id, user, repository.personName(id, pid), today);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
