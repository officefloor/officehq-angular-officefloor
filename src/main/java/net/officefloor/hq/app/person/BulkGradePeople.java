package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Gives each selected person, in list order, the grade from the from-date exactly as the person form
 * would: the same save, then its PERSON_EDITED line and the figures it moved.
 */
public class BulkGradePeople {
    public void grade(@Val ValidBulkGrade request, PersonRepository repository, Audit audit, Rollup rollup,
            Out<BulkGraded> result) throws InvalidPersonException, PersonConflictException {
        ApplyPerson apply = new ApplyPerson();
        RecordPersonEdited record = new RecordPersonEdited();
        List<PersonResponse> changed = new ArrayList<>();
        for (Person person : request.people()) {
            PersonRequest edit = new PersonRequest(request.user(), person.name(), request.grade(), person.version(),
                    request.from(), person.terms() == null ? "" : person.terms().toString(), person.contact());
            PersonResponse[] edited = new PersonResponse[1];
            TermsChanged[] terms = new TermsChanged[1];
            apply.apply(edit, person, repository, value -> edited[0] = value, value -> terms[0] = value);
            record.record(edit, person, edited[0], terms[0], audit, rollup);
            changed.add(edited[0]);
        }
        result.set(new BulkGraded(changed.size(), changed));
    }
}
