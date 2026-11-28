package net.officefloor.hq.app.grade;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward merges a grade into another: every person whose grade in force today is the merged grade
 * is given the other from the sheet's today, in list order, each exactly as the person form would (with
 * the same PERSON_EDITED and rollup lines); the merge is retroactive, so every grade record of each moved
 * person on the merged grade then becomes the other. Then the rollup lines of all the merge moved. The same grade twice, or anyone but a steward, is refused
 * and writes nothing.
 */
public class MergeGrade {
    public void merge(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            SheetRepository sheets, SettingRepository settings, GradeRepository grades, PersonRepository people,
            Audit audit, Rollup rollup, ObjectResponse<GradeMergeResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseArchived(id);
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward may merge grades.");
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        List<String> known = grades.all(id);
        if (!known.contains(from) || !known.contains(into))
            throw new InvalidSheetException("Choose two of the sheet's grades.");
        if (from.equals(into)) throw new InvalidSheetException("Choose two different grades to merge.");

        List<PersonResponse> moving = new ArrayList<>();
        for (PersonResponse p : people.list(id)) if (from.equals(p.grade())) moving.add(p);
        if (!moving.isEmpty()) grades.requireChoosable(id, into);

        int merged = 0;
        Rollup.Snapshot mergeBefore = rollup.snapshot(id);
        audit.hold();
        try {
            audit.record("GRADE_MERGED sheet=" + id + " by=" + by + " from=" + from + " into=" + into);
            for (PersonResponse before : moving) {
                Rollup.Snapshot figuresBefore = rollup.snapshot(id);
                if (!people.update(id, before.id(), before.version(), before.name(), before.contact()))
                    throw new InvalidSheetException("Someone else has changed " + before.name() + "; try again.");
                people.recordGrade(id, before.id(), today, into);
                PersonResponse saved = people.find(id, before.id());
                String gradeToday = saved != null ? saved.grade() : into;
                audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " name=" + before.name() + " grade=" + gradeToday);
                rollup.report(id, by, figuresBefore);
                merged++;
            }
            // The merge is retroactive: every grade record of a moved person on the merged grade becomes the other.
            for (PersonResponse before : moving) people.regradeAll(id, before.id(), from, into);
            // Then the figures the merge as a whole moved.
            rollup.report(id, by, mergeBefore);
        } catch (InvalidSheetException | RuntimeException e) {
            audit.discard();
            throw e;
        }
        audit.release();
        response.send(new GradeMergeResponse(merged));
    }
}
