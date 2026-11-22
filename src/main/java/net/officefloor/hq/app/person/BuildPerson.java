package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person to the sheet. */
public class BuildPerson {
    public void build(@Val PersonChange change, PersonRepository repository, NameTree tree, Audit audit, Rollup rollup, Out<Person> personOut)
            throws InvalidPersonException {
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
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        Person person = repository.insert(change.sheetId(), change.name(), change.grade(), change.terms(), change.contact());
        audit.record("PERSON_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                + " name=" + person.name() + " grade=" + person.grade()
                + (person.terms() == null ? "" : " terms=" + person.terms())
                + (person.contact() == null ? "" : " contact=" + person.contact()));
        rollup.record(change.sheetId(), change.user(), before);
        personOut.set(person);
    }
}
