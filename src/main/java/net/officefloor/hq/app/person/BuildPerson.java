package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a new person to the sheet, refusing a name already in use on it (as a name or an alias). */
public class BuildPerson {

    public void build(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository, SheetTree tree)
            throws InvalidPersonException {
        PersonChecks.requireGrade(sheet, request.grade());
        if (sheet.isGradeRetired(request.grade())) {
            throw new InvalidPersonException(PersonChecks.retiredGrade(request.grade()));
        }
        if (repository.nameOrAliasTaken(sheet.getId(), request.name())) {
            throw new InvalidPersonException(ApplyPerson.NAME_IN_USE);
        }
        if (tree.takenInTree(sheet.getId(), request.name())) {
            throw new InvalidPersonException(SheetTree.NAME_IN_TREE);
        }
        if (ApplyPerson.contactTaken(repository, sheet.getId(), request.contact(), null)) {
            throw new InvalidPersonException(ApplyPerson.CONTACT_IN_USE);
        }
        Person person = new Person(sheet.getId(), request.name(), request.grade());
        if (request.termsFromDate() != null) {
            person.recordTerms(request.termDays(), request.termsFromDate());
        } else {
            person.setTerms(request.termDays());
        }
        person.setContact(request.contact());
        person.setTags(request.tags());
        sheet.useTags(request.tags());
        person.setPosition(repository.nextPosition(sheet.getId()));
        repository.save(person);
    }
}
