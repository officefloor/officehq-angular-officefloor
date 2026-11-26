package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds a hold to a person of the sheet, from the validated date (blank: the sheet's today) to the optional to-date,
 * and publishes the sheet. Refused when the to-date is before the from-date. While the hold is in force on the sheet's
 * today they get no cut of a pool (their share is spread over the others); their claims count in every total.
 */
public class ApplyHold {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidHold hold, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        LocalDate from = hold.from() == null ? today : hold.from();
        if (hold.to() != null && hold.to().isBefore(from)) {
            throw new InvalidPersonException("A hold's to-date cannot be before its from-date");
        }
        repository.lockPerson(id, pid);
        Sheet before = repository.find(id);
        repository.addHold(id, pid, from, hold.to());
        audit.personHeld(id, user, repository.personName(id, pid), from);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
