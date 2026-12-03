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
            @Val PersonRequest request, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, SheetRepository sheets, Audit audit, Rollup rollup, Out<PersonResponse> person)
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
        if (choosesRetired(grades, id, stored, request)) {
            throw new InvalidPersonException(net.officefloor.hq.app.grade.GradeRepository.refusal(request.grade()));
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
        if (!edit(id, pid, stored, request, people, sheets, audit, rollup)) {
            // saved by someone else between the check above and this write
            throw new PersonConflictException(people.find(id, pid)
                    .orElseThrow(() -> new PersonNotFoundException(id, personId)));
        }
        PersonResponse edited = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        person.set(edited);
    }

    /**
     * Whether the edit chooses a retired grade: one that records a grade (a from-date given, or the grade changed from
     * the one the row showed) that is retired on the sheet. An edit leaving a retired grade as it was chooses nothing.
     */
    static boolean choosesRetired(net.officefloor.hq.app.grade.GradeRepository grades, String id, PersonResponse stored,
            PersonRequest request) {
        boolean records = request.gradeFrom() != null || !request.grade().equals(stored.grade());
        return records && grades.isRetired(id, request.grade());
    }

    /**
     * Save a checked edit of a stored person as the form does: name, grade (recorded from the from-date or the
     * sheet's today when given or changed), terms (recorded from their from-date when given) and contact, audited PERSON_EDITED and rolled up. False when the
     * stored person moved on past the request's version (nothing written).
     */
    static boolean edit(String id, long pid, PersonResponse stored, PersonRequest request, PersonRepository people,
            SheetRepository sheets, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.take(id);
        if (!people.update(id, pid, request.name(), request.version())) {
            return false;
        }
        // a save leaving the grade as the row showed it, with no from-date, records no grade
        if (request.gradeFrom() != null || !request.grade().equals(stored.grade())) {
            LocalDate from = request.gradeFrom() != null ? LocalDate.parse(request.gradeFrom())
                    : sheets.today(id).orElseThrow();
            people.setGrade(id, pid, request.grade(), from);
        }
        Integer terms = request.terms() == null ? null : Integer.valueOf(request.terms());
        // terms with a from-date are recorded from it; without one, terms changed from those the row showed are
        // recorded from the beginning of time
        boolean termsChanged = request.termsFrom() != null || !java.util.Objects.equals(terms, stored.terms());
        if (request.termsFrom() != null) {
            people.setTermsFrom(id, pid, terms, LocalDate.parse(request.termsFrom()));
        } else if (termsChanged) {
            people.setTerms(id, pid, terms);
        }
        boolean contactChanged = !java.util.Objects.equals(request.contact(), stored.contact());
        if (contactChanged) {
            people.setContact(id, pid, request.contact());
        }
        if (!java.util.Objects.equals(request.tags(), stored.tags())) {
            people.setTags(id, pid, request.tags());
        }
        PersonResponse edited = people.find(id, pid).orElseThrow();
        java.util.List<String> fields = new java.util.ArrayList<>();
        fields.add("name=" + edited.name());
        fields.add("grade=" + edited.grade());
        if (termsChanged) {
            fields.add("terms=" + (edited.terms() == null ? "" : edited.terms()));
        }
        if (contactChanged) {
            fields.add("contact=" + (request.contact() == null ? "" : request.contact()));
        }
        audit.change("PERSON_EDITED", id, request.user().trim(), fields.toArray(String[]::new));
        rollup.record(id, request.user().trim(), before);
        return true;
    }
}
