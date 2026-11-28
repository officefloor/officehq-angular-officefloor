package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Retire the selected people together from a date. Each is retired in list order (by their
 * positions) exactly as the row's retire would, with the same PERSON_RETIRED and rollup lines.
 * Everything is checked first: a refusal changes no one. A viewer may retire no one: the action
 * reports 0 retired and writes nothing.
 */
public class BulkRetirePeople {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody BulkRetireRequest request,
            SheetRepository sheets, PersonRepository people, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<BulkRetireResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseArchived(id);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate from = RetirePerson.date(request == null ? null : new RetireRequest(by, request.from()), today);

        Set<Long> wanted = new LinkedHashSet<>();
        if (request != null && request.personIds() != null)
            for (Long pid : request.personIds()) if (pid != null) wanted.add(pid);
        if (wanted.isEmpty()) throw new InvalidSheetException("Select the people to retire first.");
        List<PersonResponse> selected = new ArrayList<>();
        for (PersonResponse p : people.list(id)) if (wanted.remove(p.id())) selected.add(p);
        if (!wanted.isEmpty()) throw new InvalidSheetException("No such person.");
        // A viewer may change no one: the selection is checked, and no one is retired.
        if ("viewer".equals(settings.role(id, by))) {
            response.send(new BulkRetireResponse(0));
            return;
        }

        int retired = 0;
        for (PersonResponse person : selected) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            people.retire(id, person.id(), from);
            audit.record("PERSON_RETIRED sheet=" + id + " by=" + by + " name=" + person.name() + " from=" + from);
            rollup.report(id, by, figuresBefore);
            retired++;
        }
        response.send(new BulkRetireResponse(retired));
    }
}
