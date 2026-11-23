package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a new person to the sheet, refusing a name already in use on it. */
public class BuildPerson {

    public void build(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository)
            throws InvalidPersonException {
        if (repository.findBySheetIdAndNameKey(sheet.getId(), Person.nameKey(request.name())).isPresent()) {
            throw new InvalidPersonException(ApplyPerson.NAME_IN_USE);
        }
        if (ApplyPerson.contactTaken(repository, sheet.getId(), request.contact(), null)) {
            throw new InvalidPersonException(ApplyPerson.CONTACT_IN_USE);
        }
        Person person = new Person(sheet.getId(), request.name(), request.grade());
        person.setTerms(request.termDays());
        person.setContact(request.contact());
        repository.save(person);
    }
}
