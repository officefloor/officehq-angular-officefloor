package net.officefloor.hq.app.person;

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
 * A steward merges a person into another on the sheet (see {@link PersonRepository#merge}): neither
 * the same person nor either of them retired. The merged person leaves the sheet. Audits PERSON_MERGED
 * and the figures it moves. The merge is kept so it can be undone ({@link UndoMerge}). A refused merge writes nothing. Responds with the person merged into.
 */
public class MergePerson {
    public void merge(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody MergeRequest request, SheetRepository sheets, PersonRepository people, Audit audit,
            Rollup rollup, SettingRepository settings, MergeLogRepository mergeLog, ObjectResponse<PersonResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can merge people.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse from = people.find(id, pid);
        if (from == null) throw new InvalidSheetException("No such person.");
        if (request == null || request.intoId() == null)
            throw new InvalidSheetException("Choose the person to merge into.");
        PersonResponse into = people.find(id, request.intoId());
        if (into == null) throw new InvalidSheetException("No such person to merge into on this sheet.");
        if (into.id() == from.id()) throw new InvalidSheetException("A person cannot be merged into themselves.");
        if (from.retiredFrom() != null)
            throw new InvalidSheetException(from.name() + " is retired and cannot be merged.");
        if (into.retiredFrom() != null)
            throw new InvalidSheetException(into.name() + " is retired; no one can be merged into them.");
        Rollup.Snapshot before = rollup.snapshot(id);
        long mergeId = mergeLog.record(id, from.id(), into.id(), from.name(), sheets.today(id), by);
        people.merge(id, from.id(), into.id(), from.name());
        mergeLog.merged(id, mergeId, into.id(), from.name());
        audit.record("PERSON_MERGED sheet=" + id + " by=" + by + " from=" + from.name() + " into=" + into.name());
        rollup.report(id, by, before);
        response.send(people.find(id, into.id()));
    }
}
