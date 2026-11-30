package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Refuses an add of a person on a retired grade. */
public class RefuseRetiredGrade {
    public void refuse(@PathVariable("sheetId") String sheetId, @Val PersonRequest request, PersonRepository repository)
            throws InvalidPersonException {
        PersonChecks.refuseRetired(sheetId, request, null, repository);
    }
}
