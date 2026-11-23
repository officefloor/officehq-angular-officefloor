package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Hold each selected person, in list order, over the dates exactly as the row's hold does, each with its
 * PERSON_HELD and rollup lines. A selected person not on the sheet refuses the whole change before anything is
 * written. A viewer can hold nobody: their bulk hold holds no one and reports 0 held.
 */
public class ApplyBulkHold {
    public void apply(@Val BulkHoldChange change, PersonRepository people, SettingsRepository settings, Audit audit,
            Rollup rollup, Out<BulkHoldResponse> out) throws PersonNotFoundException {
        HoldChange hold = change.hold();
        List<Person> selected = people.list(hold.sheetId()).stream()
                .filter(p -> change.personIds().contains(p.id())).toList();
        if (selected.size() != change.personIds().size()) {
            throw new PersonNotFoundException(change.personIds().stream()
                    .filter(id -> selected.stream().noneMatch(p -> p.id() == id)).findFirst().orElseThrow().toString());
        }
        if (settings.isViewer(hold.sheetId(), hold.user())) {
            out.set(new BulkHoldResponse(0));
            return;
        }
        int held = 0;
        for (Person p : selected) {
            ApplyHold.hold(hold, p, people, audit, rollup);
            held++;
        }
        out.set(new BulkHoldResponse(held));
    }
}
