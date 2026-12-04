package net.officefloor.hq.app.grade;

import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonConflictException;
import net.officefloor.hq.app.person.PersonFields;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/grades/merge: a steward merges a grade into another. GRADE_MERGED is written,
 * then every person whose grade in force on the sheet's today is the merged grade is given the other from
 * the sheet's today, in list order, exactly as the person form would (PERSON_EDITED and the roll-up lines).
 * The merge is retroactive: every grade record of each person moved that is on the merged grade then becomes the
 * other grade, whatever its date, so all their claims use the other grade's rates, terms and thresholds (frozen
 * and statement-bound figures are stored and unchanged). Then the roll-up lines of the merge as a whole.
 * Refused, writing nothing, for anyone but a steward, the same grade twice, a grade that is not one of the sheet's,
 * a retired grade to merge into, or an archived sheet.
 */
public class MergeGrade {
    public void merge(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            PersonStore store, GradeStore grades, SettingsStore settings, Audit audit, Rollup rollup,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<GradeMergeResult> response) throws InvalidSheetRequestException, PersonConflictException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (settings.isArchived(sheet)) {
            throw new InvalidSheetRequestException("The sheet is archived: nothing on it can be changed.");
        }
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can merge grades.");
        }
        String from = grade(grades, sheet, request == null ? null : request.from());
        String into = grade(grades, sheet, request == null ? null : request.into());
        if (from.equals(into)) {
            throw new InvalidSheetRequestException("Choose two different grades to merge.");
        }
        grades.refuseIfRetired(sheet, into);
        audit.record("GRADE_MERGED sheet=" + sheet + " by=" + by + " from=" + from + " into=" + into);
        Rollup.Snapshot start = rollup.snapshot(sheet);
        int merged = 0;
        java.util.List<Long> moved = new java.util.ArrayList<>();
        for (Person p : store.list(sheet)) {
            if (!from.equals(p.grade())) continue;
            PersonFields fields = new PersonFields(p.name(), into, null, null, p.terms(), p.contact(), p.tags());
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person updated = store.update(sheet, p.id(), fields);
            if (updated == null) continue;
            audit.record("PERSON_EDITED sheet=" + sheet + " by=" + by + " name=" + updated.name() + " grade="
                    + updated.grade()
                    + (Objects.equals(p.terms(), updated.terms()) ? ""
                            : " terms=" + (updated.terms() == null ? "" : updated.terms())));
            rollup.report(sheet, by, before);
            moved.add(p.id());
            merged++;
        }
        // retroactive: every grade record of a moved person on the merged grade becomes the other grade
        for (Long id : moved) {
            store.regradeAll(sheet, id, from, into);
        }
        // the merge as a whole: the figures that moved since before it
        rollup.report(sheet, by, start);
        response.send(new GradeMergeResult(merged));
    }

    private static String grade(GradeStore grades, String sheet, String raw) throws InvalidSheetRequestException {
        String g = raw == null ? "" : raw.trim().toUpperCase();
        grades.refuseUnknown(sheet, g);
        return g;
    }
}
