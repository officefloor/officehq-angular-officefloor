package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Merge a grade into another (steward only): every person whose grade in force on the sheet's today is the merged
 * grade is given the other from the sheet's today, in list order, each exactly as the person form would (name, terms
 * and contact kept), with the same PERSON_EDITED and rollup lines. Writes GRADE_MERGED from= into= first, and
 * then, retroactively, every grade record of each moved person on the merged grade becomes the other grade (so all
 * their claims, whatever their date, use the other grade's rates, terms and thresholds; frozen and statement-bound
 * figures are kept), and after the people the rollup lines for all that the merge moved. The same grade twice, an unknown grade, or anyone
 * but a steward is refused, writing nothing. Responds with the sheet and how many people were moved.
 */
public class MergeGrade {
    public void merge(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GradeMergeResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        if (by == null || by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can merge grades.");
        }
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String into = request == null || request.into() == null ? "" : request.into().trim();
        if (!People.isGrade(store, id, from) || !People.isGrade(store, id, into)) {
            throw new InvalidSheetException("The grades must be grades on the sheet.");
        }
        if (from.equals(into)) {
            throw new InvalidSheetException("Choose two different grades to merge.");
        }
        List<PersonResponse> moving = new ArrayList<>();
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            if (from.equals(store.gradeToday(id, p.id()))) {
                store.checkGradeForEdit(id, p.id(), into, null);
                moving.add(p);
            }
        }
        Rollup start = Rollup.of(id, store);
        audit.record(AuditLines.line("GRADE_MERGED", id, user, "from=" + from, "into=" + into));
        int merged = 0;
        List<PersonResponse> moved = new ArrayList<>();
        for (PersonResponse p : moving) {
            Rollup before = Rollup.of(id, store);
            Integer terms = store.personTerms(id, p.id());
            String gradeToday = store.updatePerson(id, p.id(), p.name(), into, null, terms, p.contact(), null);
            if (gradeToday == null) {
                continue;
            }
            merged++;
            moved.add(p);
            audit.record(AuditLines.line("PERSON_EDITED", id, user, "name=" + p.name(), "grade=" + gradeToday));
            Rollup.record(before, id, user, store, audit);
        }
        // retroactive: every grade record of a moved person on the merged grade becomes the other grade
        for (PersonResponse p : moved) {
            store.regradeRecords(id, p.id(), from, into);
        }
        SheetResponse sheet = Rollup.record(start, id, user, store, audit);
        response.send(new GradeMergeResponse(sheet, merged));
    }
}
