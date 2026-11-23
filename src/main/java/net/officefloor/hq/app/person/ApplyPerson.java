package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import java.time.LocalDate;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Change the person's name, and record the form's grade from its from-date (blank: the sheet's
 * today), keeping the grades already recorded — except that a save leaving the grade as the row
 * showed it (the one in force on the sheet's today), with the from-date blank, records nothing.
 */
public class ApplyPerson {
    public void apply(@PathVariable("personId") String personId, @Val PersonChange change,
            PersonRepository repository, NameTree tree, SheetRepository sheets, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingsRepository settings, Out<Person> personOut) throws PersonNotFoundException, InvalidPersonException,
            PersonConflictException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        Person current = repository.find(change.sheetId(), id).orElseThrow(() -> new PersonNotFoundException(personId));
        if (change.version() != null && change.version() != current.version()) {
            throw new PersonConflictException();
        }
        // a retired grade may be kept (left as the row showed it, with no from-date), never chosen
        if (change.gradeFrom() != null || !change.grade().equals(current.grade())) {
            PersonRules.refuseRetired(change.sheetId(), change.grade(), settings);
        }
        if (repository.nameTaken(change.sheetId(), change.name(), id)) {
            throw new InvalidPersonException("The name " + change.name() + " is already on this sheet");
        }
        if (repository.aliasTaken(change.sheetId(), change.name())) {
            throw new InvalidPersonException("The name " + change.name() + " is already an alias on this sheet");
        }
        java.util.Set<String> used = tree.usedElsewhere(change.sheetId());
        if (used.contains(NameTree.key(change.name()))) {
            throw new InvalidPersonException("The name " + change.name() + " is already used on a sheet of this sheet's tree");
        }
        for (String alias : current.aliases()) {
            if (used.contains(NameTree.key(alias))) {
                throw new InvalidPersonException("The alias " + alias + " is already used on a sheet of this sheet's tree");
            }
        }
        if (repository.contactTaken(change.sheetId(), change.contact(), id)) {
            throw new InvalidPersonException("The contact " + change.contact() + " is already on this sheet");
        }
        personOut.set(edit(change, id, current, repository, sheets, audit, rollup));
    }

    /**
     * Save the change to the person read as {@code current}, as the person form does: the name, the
     * grade from its from-date, the terms; then its PERSON_EDITED and rollup lines. The person as saved.
     */
    static Person edit(PersonChange change, long id, Person current, PersonRepository repository, SheetRepository sheets,
            Audit audit, Rollup rollup) throws PersonConflictException {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        if (!repository.update(change.sheetId(), id, change.name(), change.version())) {
            throw new PersonConflictException();      // saved by someone else since it was read above
        }
        if (change.gradeFrom() != null || !change.grade().equals(current.grade())) {
            LocalDate from = change.gradeFrom() != null ? change.gradeFrom()
                    : sheets.find(change.sheetId()).orElseThrow().today();
            repository.recordGrade(id, change.grade(), from);
        }
        // Terms with a from-date are recorded from it (replacing those already from that date); without one they
        // are the terms from the beginning of time — unless they are left as the row showed them (in force today).
        boolean termsChanged = change.termsFrom() != null || !java.util.Objects.equals(change.terms(), current.terms());
        if (change.termsFrom() != null) {
            repository.recordTerms(id, change.terms(), change.termsFrom());
        } else if (termsChanged) {
            repository.setTerms(change.sheetId(), id, change.terms());
        }
        boolean contactChanged = !java.util.Objects.equals(change.contact(), current.contact());
        if (contactChanged) {
            repository.setContact(change.sheetId(), id, change.contact());
        }
        if (change.tags() != null) {
            String tags = change.tags().isEmpty() ? null : change.tags();
            if (!java.util.Objects.equals(tags, current.tags())) {
                repository.setTags(change.sheetId(), id, tags);
            }
        }
        Person person = repository.find(change.sheetId(), id).orElseThrow();
        audit.record("PERSON_EDITED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " grade=" + person.grade()
                + (termsChanged ? " terms=" + (person.terms() == null ? "" : person.terms()) : "")
                + (contactChanged ? " contact=" + (person.contact() == null ? "" : person.contact()) : ""));
        rollup.record(change.sheetId(), change.user(), before);
        return person;
    }
}
