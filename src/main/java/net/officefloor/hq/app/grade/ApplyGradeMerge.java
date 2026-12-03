package net.officefloor.hq.app.grade;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Merges a grade into another (GRADE_MERGED): every person whose grade in force on the sheet's today is the merged
 * grade is given the other from the sheet's today, in list order, exactly as the person form's save would (the
 * version raised, PERSON_EDITED and the rollup lines), then the rollup lines of the merge as a whole. Then, retroactively, every grade record of each moved
 * person on the merged grade becomes the other grade. A retired grade to merge into is refused.
 */
public class ApplyGradeMerge {
    public void apply(@PathVariable("sheetId") String sheetId, @Val GradeMergeRequest request, SheetRepository sheets,
            GradeRepository grades, PersonRepository people, Audit audit, Rollup rollup, Out<GradeMergeResponse> out)
            throws SheetNotFoundException, InvalidGradeException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        List<PersonResponse> moving = people.list(id).stream().filter(p -> request.from().equals(p.grade())).toList();
        if (!moving.isEmpty() && grades.isRetired(id, request.into())) {
            throw new InvalidGradeException(GradeRepository.refusal(request.into()));
        }
        Rollup.Snapshot start = rollup.take(id);
        audit.change("GRADE_MERGED", id, request.user(), "from=" + request.from(), "into=" + request.into());
        List<PersonResponse> changed = new ArrayList<>();
        for (PersonResponse stored : moving) {
            long pid = stored.id();
            if (!people.lock(id, pid)) {
                continue;
            }
            Rollup.Snapshot before = rollup.take(id);
            people.update(id, pid, stored.name(), null);
            people.setGrade(id, pid, request.into(), today);
            PersonResponse edited = people.find(id, pid).orElse(stored);
            audit.change("PERSON_EDITED", id, request.user(), "name=" + edited.name(), "grade=" + edited.grade());
            rollup.record(id, request.user(), before);
            changed.add(edited);
        }
        // the merge is retroactive: every grade record of a moved person on the merged grade becomes the other
        for (PersonResponse moved : changed) {
            people.regrade(id, moved.id(), request.from(), request.into());
        }
        // then the merge as a whole: the figures that moved since before it
        rollup.record(id, request.user(), start);
        out.set(new GradeMergeResponse(changed.size(), changed));
    }
}
