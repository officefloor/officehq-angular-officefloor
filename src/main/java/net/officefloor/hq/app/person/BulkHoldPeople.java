package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Holds each selected person, in list order, exactly as the row's hold would: the person's row is
 * locked and re-read, the hold added, then its PERSON_HELD line and the figures it moved.
 */
public class BulkHoldPeople {
    public void hold(@Val ValidBulkHold request, PersonRepository repository, Audit audit, Rollup rollup,
            Out<BulkHeld> result) throws InvalidPersonException {
        AddPersonHold add = new AddPersonHold();
        RecordPersonHold record = new RecordPersonHold();
        ValidHold hold = request.hold();
        List<PersonResponse> held = new ArrayList<>();
        for (Person selected : request.people()) {
            Person person = repository.findForUpdate(hold.sheetId(), selected.id())
                    .orElseThrow(() -> new InvalidPersonException("That person is not on this sheet."));
            PersonResponse[] done = new PersonResponse[1];
            add.hold(hold, person, repository, value -> done[0] = value);
            record.record(hold, done[0], audit, rollup);
            held.add(done[0]);
        }
        result.set(new BulkHeld(held.size(), held));
    }
}
