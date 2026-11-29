package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Retires each selected person, in list order, from the date exactly as the row's retire would: the
 * same save, then its PERSON_RETIRED line and the figures it moved.
 */
public class BulkRetirePeople {
    public void retire(@Val ValidBulkRetire request, PersonRepository repository, Audit audit, Rollup rollup,
            Out<BulkRetired> result) {
        RetirePerson retire = new RetirePerson();
        RecordPersonRetired record = new RecordPersonRetired();
        List<PersonResponse> retired = new ArrayList<>();
        for (Person person : request.people()) {
            PersonResponse[] done = new PersonResponse[1];
            retire.retire(request.retire(), person, repository, value -> done[0] = value);
            record.record(request.retire(), person, audit, rollup);
            retired.add(done[0]);
        }
        result.set(new BulkRetired(retired.size(), retired));
    }
}
