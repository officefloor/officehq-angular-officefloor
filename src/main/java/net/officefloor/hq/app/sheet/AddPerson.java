package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Add a person to a sheet. A blank name or an unknown grade is refused and nothing changes. */
public class AddPerson {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PersonRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = People.name(request);
        String grade = People.grade(request, store, id);
        Integer terms = People.terms(request);
        java.time.LocalDate termsFrom = People.termsFrom(request);
        String contact = People.contact(request);
        java.util.List<String> tags = People.tags(request);
        store.ensure(id);
        store.checkGradeForNewPerson(id, grade);
        Rollup before = Rollup.of(id, store);
        // terms with a from-date are recorded from that date; without, from the beginning of time
        store.addPerson(id, name, grade, termsFrom == null ? terms : null, contact);
        if (termsFrom != null) {
            terms = store.personTermsToday(id, store.setNewestPersonTermsFrom(id, termsFrom, terms));
        }
        if (tags != null && !tags.isEmpty()) {
            store.setNewestPersonTags(id, tags);
        }
        java.util.List<String> fields = new java.util.ArrayList<>(
                java.util.List.of("name=" + name, "grade=" + grade));
        if (terms != null) {
            fields.add("terms=" + terms);
        }
        if (contact != null) {
            fields.add("contact=" + contact);
        }
        audit.record(AuditLines.line("PERSON_ADDED", id, user, fields.toArray(String[]::new)));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
