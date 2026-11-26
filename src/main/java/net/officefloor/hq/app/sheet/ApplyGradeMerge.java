package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Merges a grade into another (a steward only): writes GRADE_MERGED, then gives every person whose grade in force on
 * the sheet's today is the merged grade the other grade from the sheet's today, in list order, exactly as saving the
 * person form with that grade would (the person's version moves on; PERSON_EDITED and the rollup records are written),
 * then, retroactively, turns every grade record of each person moved on the merged grade into the other grade (so all
 * their claims, whatever their date, use the other grade's rates, terms and thresholds), then the rollup records of the merge as a whole.
 * Refused, changing nothing, when the user is not a steward or the other grade is retired.
 */
public class ApplyGradeMerge {
    public void apply(@PathVariable("sheetId") String sheetId, @Val GradeMergeRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GradeMergeResult> result) throws InvalidSheetIdException, InvalidGradeException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidGradeException("Only a steward may merge grades");
        }
        if (repository.isGradeRetired(id, request.into())) {
            throw new InvalidGradeException("Grade " + request.into() + " is retired and cannot be merged into");
        }
        LocalDate today = repository.today(id);
        Sheet sheet = repository.find(id);
        List<Long> merging = new ArrayList<>();
        if (sheet != null && today != null) {
            Grades grades = repository.grades(id);
            for (Person p : sheet.people()) {
                if (request.from().equals(grades.on(p.id(), today))) {
                    merging.add(p.id());
                }
            }
        }
        audit.gradeMerged(id, user, request.from(), request.into());
        Sheet start = repository.find(id);
        for (long pid : merging) {
            Sheet before = repository.find(id);
            repository.touchPerson(id, pid);
            repository.setGrade(id, pid, request.into(), today);
            Sheet after = repository.find(id);
            audit.personEdited(id, user, repository.personName(id, pid), repository.grades(id).on(pid, today), null, null);
            audit.rollup(id, user, before, after);
        }
        for (long pid : merging) {
            repository.regrade(id, pid, request.from(), request.into()); // retroactive: every record on the merged grade
        }
        Sheet end = repository.find(id);
        if (!merging.isEmpty()) {
            audit.rollup(id, user, start, end); // then the merge's rollup as a whole
        }
        result.set(new GradeMergeResult(end, merging.size()));
    }
}
