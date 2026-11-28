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
 * Give a person the chosen grade from the sheet's today from their row, exactly as saving the person
 * form with that grade (and everything else left as it is) would, with the same PERSON_EDITED and
 * rollup lines. A refused grade writes nothing.
 */
public class GradePerson {
    public void grade(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody GradeRequest request, SheetRepository sheets, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, 
            SettingRepository settings, Audit audit, Rollup rollup, ObjectResponse<PersonResponse> response)
            throws InvalidSheetException, PersonConflictException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String grade = PersonFields.grade(
                new PersonRequest(by, null, request == null ? null : request.grade(), null, null, null, null), grades.all(id));
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        PersonResponse before = people.find(id, pid);
        if (before == null) throw new InvalidSheetException("No such person.");
        Long from = request.version() != null ? request.version() : before.version();
        if (!from.equals(before.version())) throw conflict();
        if (!grade.equals(before.grade())) grades.requireChoosable(id, grade);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!people.update(id, pid, from, before.name(), before.contact())) throw conflict();
        // The grade the row showed, left as it was, records nothing (as the form with no from-date).
        if (!grade.equals(before.grade())) people.recordGrade(id, pid, today, grade);
        PersonResponse saved = people.find(id, pid);
        String gradeToday = saved != null ? saved.grade() : grade;
        audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " name=" + before.name() + " grade=" + gradeToday);
        rollup.report(id, by, figuresBefore);
        response.send(saved != null ? saved : new PersonResponse(pid, before.name(), grade, from + 1));
    }

    private static PersonConflictException conflict() {
        return new PersonConflictException(
                "Someone else has changed this person since the list was loaded; reload the sheet and try again.");
    }
}
