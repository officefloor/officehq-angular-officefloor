package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person to the sheet. */
public class BuildPerson {
    public void build(@Val PersonChange change, PersonRepository repository, NameTree tree, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingsRepository settings, Out<Person> personOut) throws InvalidPersonException {
        PersonRules.refuseRetired(change.sheetId(), change.grade(), settings);
        checkFree(change, repository, tree);
        personOut.set(add(change, repository, audit, rollup));
    }

    /** Refuse the new person when their name or contact is already taken on the sheet (or its tree). */
    static void checkFree(PersonChange change, PersonRepository repository, NameTree tree) throws InvalidPersonException {
        if (repository.nameTaken(change.sheetId(), change.name(), PersonRepository.NO_PERSON)) {
            throw new InvalidPersonException("The name " + change.name() + " is already on this sheet");
        }
        if (repository.aliasTaken(change.sheetId(), change.name())) {
            throw new InvalidPersonException("The name " + change.name() + " is already an alias on this sheet");
        }
        if (tree.taken(change.sheetId(), change.name())) {
            throw new InvalidPersonException("The name " + change.name() + " is already used on a sheet of this sheet's tree");
        }
        if (repository.contactTaken(change.sheetId(), change.contact(), PersonRepository.NO_PERSON)) {
            throw new InvalidPersonException("The contact " + change.contact() + " is already on this sheet");
        }
    }

    /** Add the checked person as the person form does, with its PERSON_ADDED and rollup lines. */
    static Person add(PersonChange change, PersonRepository repository, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        Person person = repository.insert(change.sheetId(), change.name(), change.grade(),
                change.termsFrom() == null ? change.terms() : null, change.contact());
        if (change.termsFrom() != null) {
            repository.recordTerms(person.id(), change.terms(), change.termsFrom());
            person = repository.find(change.sheetId(), person.id()).orElseThrow();
        }
        if (change.tags() != null && !change.tags().isEmpty()) {
            repository.setTags(change.sheetId(), person.id(), change.tags());
            person = person.withTags(change.tags());
        }
        audit.record("PERSON_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " grade=" + person.grade()
                + (person.terms() == null ? "" : " terms=" + person.terms())
                + (person.contact() == null ? "" : " contact=" + person.contact()));
        rollup.record(change.sheetId(), change.user(), before);
        return person;
    }
}
