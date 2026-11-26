package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Flags a person of the sheet with the validated reason until the until-date (blank: the sheet's today), replacing
 * any flag they had, and publishes the sheet. Only a steward may flag; writes PERSON_FLAGGED.
 */
public class ApplyFlag {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidFlag flag, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPersonException("Only a steward may flag a person");
        }
        LocalDate until = flag.until() == null ? today : flag.until();
        repository.lockPerson(id, pid);
        repository.setFlag(id, pid, flag.reason(), until);
        audit.personFlagged(id, user, repository.personName(id, pid), flag.reason(), until);
        sheet.set(repository.find(id));
    }
}
