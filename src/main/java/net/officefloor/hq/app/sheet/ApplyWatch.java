package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Toggles the signed-in user's watch on a person of the sheet (PERSON_WATCHED or PERSON_UNWATCHED) and publishes
 * the sheet. Refused when no user is signed in.
 */
public class ApplyWatch {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        String by = user == null ? "" : user.trim();
        if (by.isEmpty()) {
            throw new InvalidPersonException("Sign in to watch a person");
        }
        repository.lockPerson(id, pid);
        String name = repository.personName(id, pid);
        if (repository.isWatching(id, pid, by)) {
            repository.unwatch(id, pid, by);
            audit.personUnwatched(id, user, name);
        } else {
            repository.watch(id, pid, by);
            audit.personWatched(id, user, name);
        }
        sheet.set(repository.find(id));
    }
}
