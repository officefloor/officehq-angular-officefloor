package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest request, PersonRepository people, SheetRepository sheets, Audit audit, Rollup rollup, Out<PersonResponse> person)
            throws PersonNotFoundException, InvalidPersonException, PersonConflictException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse stored = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        if (request.version() != null && request.version() != stored.version()) {
            throw new PersonConflictException(stored);
        }
        if (people.nameTaken(id, request.name(), pid)) {
            throw InvalidPersonException.nameInUse();
        }
        // a person clashing with the sheet's tree may only be saved once nothing of theirs clashes any longer
        for (String alias : stored.aliases()) {
            if (people.usedInTree(id, alias)) {
                throw new InvalidPersonException("The alias " + alias + " is already a name or alias in this sheet's tree.");
            }
        }
        if (people.contactInUse(id, request.contact(), pid)) {
            throw InvalidPersonException.contactInUse();
        }
        Rollup.Snapshot before = rollup.take(id);
        if (!people.update(id, pid, request.name(), request.version())) {
            // saved by someone else between the check above and this write
            throw new PersonConflictException(people.find(id, pid)
                    .orElseThrow(() -> new PersonNotFoundException(id, personId)));
        }
        // a save leaving the grade as the row showed it, with no from-date, records no grade
        if (request.gradeFrom() != null || !request.grade().equals(stored.grade())) {
            LocalDate from = request.gradeFrom() != null ? LocalDate.parse(request.gradeFrom())
                    : sheets.today(id).orElseThrow(() -> new PersonNotFoundException(id, personId));
            people.setGrade(id, pid, request.grade(), from);
        }
        Integer terms = request.terms() == null ? null : Integer.valueOf(request.terms());
        boolean termsChanged = !java.util.Objects.equals(terms, stored.terms());
        if (termsChanged) {
            people.setTerms(id, pid, terms);
        }
        boolean contactChanged = !java.util.Objects.equals(request.contact(), stored.contact());
        if (contactChanged) {
            people.setContact(id, pid, request.contact());
        }
        PersonResponse edited = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        java.util.List<String> fields = new java.util.ArrayList<>();
        fields.add("name=" + edited.name());
        fields.add("grade=" + edited.grade());
        if (termsChanged) {
            fields.add("terms=" + (terms == null ? "" : terms));
        }
        if (contactChanged) {
            fields.add("contact=" + (request.contact() == null ? "" : request.contact()));
        }
        audit.change("PERSON_EDITED", id, request.user().trim(), fields.toArray(String[]::new));
        rollup.record(id, request.user().trim(), before);
        person.set(edited);
    }
}
