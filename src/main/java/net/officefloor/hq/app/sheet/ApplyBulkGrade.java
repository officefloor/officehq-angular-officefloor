package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Gives each selected person of the sheet the grade from the from-date (blank: the sheet's today), in list order,
 * exactly as saving the person form with that grade and from-date would (name and terms unchanged): the person's
 * version moves on, the grade is recorded — nothing when it is the one in force on the sheet's today and the from-date
 * is blank — and the same PERSON_EDITED and rollup records are written. Refused, changing nothing, when a selected
 * person is not on the sheet, or when the sheet is archived. A viewer changes no one (0 changed, nothing written).
 */
public class ApplyBulkGrade {
    public void apply(@PathVariable("sheetId") String sheetId, @Val BulkGradeRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<BulkGradeResult> result) throws InvalidSheetIdException, PersonNotFoundException, SheetArchivedException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        Sheet sheet = repository.find(id);
        if (sheet != null && repository.isViewer(id, user)) {
            result.set(new BulkGradeResult(sheet, 0)); // a viewer changes nothing
            return;
        }
        if (sheet != null && sheet.archived()) {
            throw new SheetArchivedException();
        }
        Set<Long> selected = new LinkedHashSet<>(request.personIds());
        Set<Long> listed = new LinkedHashSet<>();
        if (sheet != null) {
            for (Person p : sheet.people()) {
                if (selected.contains(p.id())) {
                    listed.add(p.id());
                }
            }
        }
        for (long pid : selected) {
            if (!listed.contains(pid) && !repository.personExists(id, pid)) {
                throw new PersonNotFoundException("No such person on this sheet");
            }
            listed.add(pid); // on the sheet but not listed: after those listed
        }
        boolean blank = request.from().isEmpty();
        if (repository.isGradeRetired(id, request.grade())) {
            LocalDate on = repository.today(id);
            for (long pid : listed) { // a retired grade may be kept (left as it was, with no from-date) but not chosen
                if (!(blank && request.grade().equals(repository.grades(id).on(pid, on)))) {
                    repository.checkGradeNotRetired(id, request.grade(), "");
                }
            }
        }
        int graded = 0;
        for (long pid : listed) {
            Sheet before = repository.find(id);
            repository.touchPerson(id, pid);
            LocalDate today = repository.today(id);
            String shown = repository.grades(id).on(pid, today);
            if (!(blank && request.grade().equals(shown))) {
                repository.setGrade(id, pid, request.grade(), blank ? today : LocalDate.parse(request.from()));
            }
            Sheet after = repository.find(id);
            audit.personEdited(id, user, repository.personName(id, pid), repository.grades(id).on(pid, today), null, null);
            audit.rollup(id, user, before, after);
            graded++;
        }
        result.set(new BulkGradeResult(repository.find(id), graded));
    }
}
