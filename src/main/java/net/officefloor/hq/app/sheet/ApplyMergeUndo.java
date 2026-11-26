package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undoes the last merge into a person of the sheet (only by the steward who made it, on the sheet-today it was made,
 * and only once): the merged person is back at the end of the list with the claims that came from them (their numbers
 * and status as they are now) and their own aliases, which leave the other's; patron and pool changes stay. Writes
 * PERSON_MERGE_UNDONE then the rollup lines, and publishes the sheet.
 */
public class ApplyMergeUndo {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            PersonMergeRepository merges, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPersonException("Only a steward may undo a merge");
        }
        PersonMergeRepository.Merge merge = merges.lastInto(id, pid);
        if (merge == null || merge.undone()) {
            throw new InvalidPersonException("There is no merge into this person to undo");
        }
        if (!merge.by().equalsIgnoreCase(by)) {
            throw new InvalidPersonException("Only the steward who made the merge may undo it");
        }
        if (!merge.on().equals(repository.today(id))) {
            throw new InvalidPersonException("A merge can only be undone on the day it was made");
        }
        if (merges.nameTaken(id, merge)) {
            throw new InvalidPersonException("Someone on the sheet now has the merged person's name");
        }
        String intoName = repository.personName(id, pid);
        Sheet before = repository.find(id);
        merges.undo(id, merge);
        audit.personMergeUndone(id, user, merge.fromName(), intoName);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
