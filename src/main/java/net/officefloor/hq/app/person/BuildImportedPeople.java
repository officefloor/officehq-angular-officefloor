package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Check every imported person is free to add, then add each in paste order as the person form would. */
public class BuildImportedPeople {
    public void build(@Val ImportPeopleChange change, PersonRepository repository, NameTree tree, Audit audit, Rollup rollup,
            Out<ImportPeopleResponse> out) throws InvalidPersonException {
        for (PersonChange p : change.people()) {
            BuildPerson.checkFree(p, repository, tree);
        }
        for (PersonChange p : change.people()) {
            BuildPerson.add(p, repository, audit, rollup);
        }
        out.set(new ImportPeopleResponse(change.people().size()));
    }
}
