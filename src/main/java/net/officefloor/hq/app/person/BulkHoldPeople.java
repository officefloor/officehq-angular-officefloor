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
 * Hold the selected people together from a date (blank: the sheet's today) to an optional date.
 * Each is held in list order (by their positions) exactly as the row's hold would, with the same
 * PERSON_HELD and rollup lines. Everything is checked first: a refusal changes no one. A viewer may
 * hold no one: the action reports 0 held and writes nothing.
 */
public class BulkHoldPeople {
    public void hold(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            SheetRepository sheets, PersonRepository people, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<BulkHoldResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseArchived(id);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate from = HoldPerson.date(request == null ? null : request.from());
        if (from == null) from = today;
        LocalDate to = HoldPerson.date(request == null ? null : request.to());
        if (to != null && to.isBefore(from))
            throw new InvalidSheetException("The hold's to-date cannot be before its from-date.");

        Set<Long> wanted = new LinkedHashSet<>();
        if (request != null && request.personIds() != null)
            for (Long pid : request.personIds()) if (pid != null) wanted.add(pid);
        if (wanted.isEmpty()) throw new InvalidSheetException("Select the people to hold first.");
        List<PersonResponse> selected = new ArrayList<>();
        for (PersonResponse p : people.list(id)) if (wanted.remove(p.id())) selected.add(p);
        if (!wanted.isEmpty()) throw new InvalidSheetException("No such person.");
        // A viewer may change no one: the selection is checked, and no one is held.
        if ("viewer".equals(settings.role(id, by))) {
            response.send(new BulkHoldResponse(0));
            return;
        }

        int held = 0;
        for (PersonResponse person : selected) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            people.hold(id, person.id(), from, to);
            audit.record("PERSON_HELD sheet=" + id + " by=" + by + " name=" + person.name() + " from=" + from);
            rollup.report(id, by, figuresBefore);
            held++;
        }
        response.send(new BulkHoldResponse(held));
    }
}
