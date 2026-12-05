package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the person to the sheet; the stored person goes to the next step. */
public class BuildPerson {
    public Person build(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository) {
        Person person = repository.insert(sheet.id(), request.name(), request.grade(), request.termsDays(), request.contactValue());
        String tags = request.tagsValue();
        if (tags == null) return person;
        repository.setTags(sheet.id(), person.id(), tags);
        return repository.find(sheet.id(), person.id());
    }
}
