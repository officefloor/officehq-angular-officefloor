package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward undoes the last merge into a person undoes it on the same sheet-today it was made
 * ({@link MergeLogRepository#undo}): the merged person is back at the end of the list with the claims that
 * came from them (as they are now) and their own aliases; patron and pool changes stay. Audits
 * PERSON_MERGE_UNDONE and the figures it moves. Refused (nothing written) on any later day, for anyone
 * but a steward, or for a person with no merge to undo. Responds with the person restored.
 */
public class UndoMerge {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferUndoRequest request, SheetRepository sheets, PersonRepository people,
            MergeLogRepository mergeLog, Audit audit, Rollup rollup, SettingRepository settings,
            ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can undo a merge.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse into = people.find(id, pid);
        if (into == null) throw new InvalidSheetException("No such person.");
        MergeLogRepository.Merge merge = mergeLog.last(id, pid);
        if (merge == null || merge.undone())
            throw new InvalidSheetException("There is no merge into " + into.name() + " to undo.");
        if (!merge.on().equals(today))
            throw new InvalidSheetException("The merge of " + merge.fromName() + " into " + into.name()
                    + " can only be undone on the day it was made (" + merge.on() + ").");
        if (people.find(id, merge.fromId()) != null)
            throw new InvalidSheetException(merge.fromName() + " is already on the sheet.");
        Rollup.Snapshot before = rollup.snapshot(id);
        mergeLog.undo(id, merge);
        PersonResponse restored = people.find(id, merge.fromId());
        audit.record("PERSON_MERGE_UNDONE sheet=" + id + " by=" + by + " name=" + restored.name() + " from="
                + into.name());
        rollup.report(id, by, before);
        response.send(restored);
    }
}
