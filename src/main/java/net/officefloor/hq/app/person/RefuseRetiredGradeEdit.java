package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;

/**
 * Refuses an edit choosing a retired grade; an edit leaving the person on the retired grade they have
 * (with no from-date) is not a choice of it.
 */
public class RefuseRetiredGradeEdit {
    public void refuse(@Val PersonRequest request, @Val Person person, PersonRepository repository)
            throws InvalidPersonException {
        PersonChecks.refuseRetired(person.sheetId(), request, person.grade(), repository);
    }
}
