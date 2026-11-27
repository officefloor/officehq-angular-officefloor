package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Edit a person on a sheet. A blank name, an unknown grade or an unknown person is refused. */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = People.name(request);
        String grade = People.grade(request, store, id);
        java.time.LocalDate from = People.gradeFrom(request);
        Integer terms = People.terms(request);
        java.time.LocalDate termsFrom = People.termsFrom(request);
        String contact = People.contact(request);
        java.util.List<String> tags = People.tags(request);
        long pid;
        try {
            pid = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        String termsBefore = store.personTermsRecord(id, pid);
        String contactBefore = store.personContact(id, pid);
        Integer termsTodayBefore = store.personTermsToday(id, pid);
        String gradeToday = store.updatePerson(id, pid, name, grade, from, terms, termsFrom, contact,
                request.version());
        if (gradeToday == null) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (tags != null) {
            store.setPersonTags(id, pid, tags);
        }
        // the terms are recorded only when the save changed them, as those in force on the sheet's today (the
        // empty value when none)
        // and the contact only when the save changed it (the empty value when cleared)
        java.util.List<String> fields = new java.util.ArrayList<>(
                java.util.List.of("name=" + name, "grade=" + gradeToday));
        // (or when the save, with no from-date, asked for terms other than those in force on the sheet's today)
        if (!termsBefore.equals(store.personTermsRecord(id, pid))
                || (termsFrom == null && !java.util.Objects.equals(terms, termsTodayBefore))) {
            Integer termsToday = store.personTermsToday(id, pid);
            fields.add("terms=" + (termsToday == null ? "" : termsToday));
        }
        if (!java.util.Objects.equals(contact, contactBefore)) {
            fields.add("contact=" + (contact == null ? "" : contact));
        }
        audit.record(AuditLines.line("PERSON_EDITED", id, user, fields.toArray(String[]::new)));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
