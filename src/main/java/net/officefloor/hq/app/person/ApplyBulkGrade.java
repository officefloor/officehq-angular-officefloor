package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Gives each selected person, in list order (the order they were added), the grade from the date
 * exactly as the person form's save would: the name and terms kept, the version raised, a
 * PERSON_EDITED line and the rollup lines for the figures that moved. Every selected person must be
 * on the sheet, else nothing is written.
 */
public class ApplyBulkGrade {
    public void apply(@PathVariable("sheetId") String sheetId, @Val BulkGradeRequest request, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades,
            SheetRepository sheets, Audit audit, Rollup rollup, Out<BulkGradeResponse> result)
            throws PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        for (Long pid : request.personIds()) {
            if (!people.lock(id, pid)) {
                throw new PersonNotFoundException(id, String.valueOf(pid));
            }
        }
        List<PersonResponse> selected = people.list(id).stream()
                .filter(p -> request.personIds().contains(p.id())).toList();
        if (grades.isRetired(id, request.grade()) && (request.from() != null
                || selected.stream().anyMatch(p -> !request.grade().equals(p.grade())))) {
            throw new InvalidPersonException(net.officefloor.hq.app.grade.GradeRepository.refusal(request.grade()));
        }
        List<PersonResponse> changed = new ArrayList<>();
        for (PersonResponse stored : selected) {
            long pid = stored.id();
            Rollup.Snapshot before = rollup.take(id);
            people.update(id, pid, stored.name(), null);
            // as the form: no from-date and the grade as the row showed it records no grade
            if (request.from() != null || !request.grade().equals(stored.grade())) {
                LocalDate from = request.from() != null ? LocalDate.parse(request.from())
                        : sheets.today(id).orElseThrow(() -> new PersonNotFoundException(id, String.valueOf(pid)));
                people.setGrade(id, pid, request.grade(), from);
            }
            PersonResponse edited = people.find(id, pid)
                    .orElseThrow(() -> new PersonNotFoundException(id, String.valueOf(pid)));
            audit.change("PERSON_EDITED", id, request.user(), "name=" + edited.name(), "grade=" + edited.grade());
            rollup.record(id, request.user(), before);
            changed.add(edited);
        }
        result.set(new BulkGradeResponse(changed.size(), changed));
    }
}
