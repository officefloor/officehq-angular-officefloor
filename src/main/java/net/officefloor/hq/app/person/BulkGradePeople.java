package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/bulk-grade: give each selected person, in list order (the order
 * they were added), the grade from the from-date, exactly as the person form would (keeping their
 * name and terms), each audited and rolled up as a single edit is. The grade and date are checked
 * first: when invalid, or nobody is selected, nothing is written. Refused on an archived sheet; for a
 * viewer it changes nobody (a count of 0), writing nothing.
 */
public class BulkGradePeople {
    public void grade(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request,
            PersonStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, net.officefloor.hq.app.settings.SettingsStore settings,
            net.officefloor.hq.app.grade.GradeStore grades,
            ObjectResponse<BulkGradeResult> response)
            throws InvalidSheetRequestException, PersonConflictException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (settings.isArchived(sheet)) {
            throw new InvalidSheetRequestException("The sheet is archived: nothing on it can be changed.");
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.ids() != null) {
            for (Long id : request.ids()) {
                if (id != null) ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidSheetRequestException("Select at least one person.");
        }
        // check the grade and date by the person form's rules (the name is checked per person)
        PersonFields check = PersonRules.check(new PersonRequest("-", request.grade(), request.gradeFrom(), null, null, null));
        List<Person> found = new ArrayList<>();
        for (Person p : store.list(sheet)) {
            if (ids.contains(p.id())) found.add(p);
        }
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        // a viewer changes nobody: the bulk grade answers that none was changed, writing nothing
        if (settings.isViewer(sheet, by)) {
            response.send(new BulkGradeResult(0, List.of()));
            return;
        }
        grades.refuseUnknown(sheet, check.grade());
        // a retired grade cannot be chosen: refused, writing nothing, when any selected person would be given it
        for (Person p : found) {
            if (check.gradeFrom() != null || !check.grade().equals(p.grade())) {
                grades.refuseIfRetired(sheet, check.grade());
            }
        }
        List<Person> changed = new ArrayList<>();
        for (Person p : found) {
            PersonFields fields = new PersonFields(p.name(), check.grade(), check.gradeFrom(), null, p.terms(), p.contact(), p.tags());
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person updated = store.update(sheet, p.id(), fields);
            if (updated == null) continue;
            audit.record("PERSON_EDITED sheet=" + sheet + " by=" + by + " name=" + updated.name() + " grade="
                    + updated.grade()
                    + (Objects.equals(p.terms(), updated.terms()) ? ""
                            : " terms=" + (updated.terms() == null ? "" : updated.terms())));
            rollup.report(sheet, by, before);
            changed.add(updated);
        }
        response.send(new BulkGradeResult(changed.size(), changed));
    }
}
