package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
 * Give the selected people a grade from a date together. Each is changed in list order (by their
 * positions) exactly as saving the person form with that grade and from-date would, with the same
 * PERSON_EDITED and rollup lines. Everything is checked first: a refusal changes no one. A viewer
 * may grade no one: the action reports 0 graded and writes nothing.
 */
public class BulkGradePeople {
    public void grade(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades, PersonRepository people, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<BulkGradeResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseArchived(id);
        PersonRequest fields = new PersonRequest(by, null, request == null ? null : request.grade(), null,
                request == null ? null : request.from(), null, null);
        String grade = PersonFields.grade(fields, grades.all(id));
        LocalDate gradeFrom = PersonFields.gradeFrom(fields);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");

        Set<Long> wanted = new LinkedHashSet<>();
        if (request != null && request.personIds() != null)
            for (Long pid : request.personIds()) if (pid != null) wanted.add(pid);
        if (wanted.isEmpty()) throw new InvalidSheetException("Select the people to grade first.");
        List<PersonResponse> selected = new ArrayList<>();
        for (PersonResponse p : people.list(id)) if (wanted.remove(p.id())) selected.add(p);
        if (!wanted.isEmpty()) throw new InvalidSheetException("No such person.");
        // A viewer may change no one: the selection is checked, and no one is graded.
        if ("viewer".equals(settings.role(id, by))) {
            response.send(new BulkGradeResponse(0));
            return;
        }

        for (PersonResponse before : selected)
            if (gradeFrom != null || !grade.equals(before.grade())) grades.requireChoosable(id, grade);
        int graded = 0;
        for (PersonResponse before : selected) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            if (!people.update(id, before.id(), before.version(), before.name(), before.contact()))
                throw new InvalidSheetException("Someone else has changed " + before.name() + "; try again.");
            if (gradeFrom != null || !grade.equals(before.grade()))
                people.recordGrade(id, before.id(), gradeFrom != null ? gradeFrom : today, grade);
            PersonResponse saved = people.find(id, before.id());
            String gradeToday = saved != null ? saved.grade() : grade;
            audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " name=" + before.name() + " grade=" + gradeToday);
            rollup.report(id, by, figuresBefore);
            graded++;
        }
        response.send(new BulkGradeResponse(graded));
    }
}
