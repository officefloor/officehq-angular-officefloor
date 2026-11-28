package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Save an edited person. A refused save writes nothing. */
public class SavePerson {
    public void save(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request, SheetRepository sheets, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades,  Audit audit,
            Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException, PersonConflictException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = PersonFields.name(request);
        String grade = PersonFields.grade(request, grades.all(id));
        LocalDate gradeFrom = PersonFields.gradeFrom(request);
        Integer terms = PersonFields.terms(request);
        LocalDate termsFrom = PersonFields.termsFrom(request);
        String contact = PersonFields.contact(request);
        java.util.List<String> tags = net.officefloor.hq.app.claim.ClaimFields.tags(request == null ? null : request.tags());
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
        Long current = before.version();
        Long from = request.version();
        if (from == null) throw new InvalidSheetException("Open the person in the editor first.");
        if (!from.equals(current)) throw conflict();
        // Keeping the grade the row showed, with no from-date, is not a choice of it.
        if (gradeFrom != null || !grade.equals(before.grade())) grades.requireChoosable(id, grade);
        PersonFields.unique(people, id, name, pid);
        for (String alias : before.aliases())
            if (people.treeNameTaken(id, alias))
                throw new InvalidSheetException("The alias " + alias + " is already in use on a sheet of this sheet's tree.");
        PersonFields.uniqueContact(people, id, contact, pid);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!people.update(id, pid, from, name, contact)) throw conflict();
        // The terms the row showed, left as they were with no from-date, record nothing.
        boolean termsRecorded = termsFrom != null || !java.util.Objects.equals(terms, before.terms());
        if (termsRecorded) people.recordTerms(id, pid, termsFrom, terms);
        if (request.tags() != null) people.setTags(id, pid, tags);
        // The grade the row showed, left as it was with no from-date, records nothing.
        if (gradeFrom != null || !grade.equals(before.grade()))
            people.recordGrade(id, pid, gradeFrom != null ? gradeFrom : today, grade);
        PersonResponse saved = people.find(id, pid);
        String gradeToday = saved != null ? saved.grade() : grade;
        Integer termsToday = saved != null ? saved.terms() : terms;
        audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " name=" + name + " grade=" + gradeToday
                + (termsRecorded ? " terms=" + (termsToday == null ? "" : termsToday) : "")
                + (java.util.Objects.equals(contact, before.contact()) ? "" : " contact=" + (contact == null ? "" : contact)));
        rollup.report(id, by, figuresBefore);
        response.send(saved != null ? saved : new PersonResponse(pid, name, grade, from + 1));
    }

    private static PersonConflictException conflict() {
        return new PersonConflictException(
                "Someone else has saved this person since you opened it. The form now shows the current values.");
    }
}
