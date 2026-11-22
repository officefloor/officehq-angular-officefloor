package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Retire each selected person, in list order, from the date exactly as the row's retire does, each
 * with its PERSON_RETIRED and rollup lines. A selected person not on the sheet refuses the whole
 * change before anything is written. A viewer can retire nobody: their bulk retire retires no one
 * and reports 0 retired.
 */
public class ApplyBulkRetire {
    public void apply(@Val BulkRetireChange change, PersonRepository people, SheetRepository sheets, SettingsRepository settings,
            Audit audit, Rollup rollup, Out<BulkRetireResponse> out) throws PersonNotFoundException {
        List<Person> selected = people.list(change.sheetId()).stream()
                .filter(p -> change.personIds().contains(p.id())).toList();
        if (selected.size() != change.personIds().size()) {
            throw new PersonNotFoundException(change.personIds().stream()
                    .filter(id -> selected.stream().noneMatch(p -> p.id() == id)).findFirst().orElseThrow().toString());
        }
        if (settings.isViewer(change.sheetId(), change.user())) {
            out.set(new BulkRetireResponse(0));
            return;
        }
        RetireChange retire = new RetireChange(change.sheetId(), change.user(), change.from());
        int retired = 0;
        for (Person p : selected) {
            ApplyRetire.retire(retire, p, people, sheets, audit, rollup);
            retired++;
        }
        out.set(new BulkRetireResponse(retired));
    }
}
