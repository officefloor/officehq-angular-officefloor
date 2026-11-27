package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Give the selected people a grade from a date (blank = the sheet's today) together. They are taken in list
 * order, and each is changed exactly as the person form would change them (name and terms kept), with the same
 * PERSON_EDITED and rollup lines. No selection, an unknown grade or a bad date is refused, writing nothing.
 * A viewer changes no one (writing nothing). Responds with the sheet and how many people were changed.
 */
public class BulkGradePeople {
    public void grade(@PathVariable("sheetId") String sheetId, @RequestBody BulkGradeRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkGradeResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Archives.refuse(id, store);
        Set<Long> selected = new HashSet<>();
        if (request != null && request.personIds() != null) {
            for (Long pid : request.personIds()) {
                if (pid != null) {
                    selected.add(pid);
                }
            }
        }
        if (selected.isEmpty()) {
            throw new InvalidSheetException("Select the people to grade.");
        }
        PersonRequest form = new PersonRequest("-", request.grade(), null, request.from(), null, null, null, null);
        String grade = People.grade(form, store, id);
        LocalDate from = People.gradeFrom(form);
        store.ensure(id);
        if (Viewers.is(id, user, store)) {
            // a viewer may not change anyone: each selected person is left as they are and none is counted
            response.send(new BulkGradeResponse(SheetResponse.of(id, store), 0));
            return;
        }
        for (Long pid : selected) {
            store.checkGradeForEdit(id, pid, grade, from);
        }
        int changed = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            if (!selected.contains(p.id())) {
                continue;
            }
            Rollup before = Rollup.of(id, store);
            Integer terms = store.personTerms(id, p.id());
            String gradeToday = store.updatePerson(id, p.id(), p.name(), grade, from, terms, p.contact(), null);
            if (gradeToday == null) {
                continue;
            }
            changed++;
            audit.record(AuditLines.line("PERSON_EDITED", id, user, "name=" + p.name(), "grade=" + gradeToday));
            Rollup.record(before, id, user, store, audit);
        }
        response.send(new BulkGradeResponse(SheetResponse.of(id, store), changed));
    }
}
