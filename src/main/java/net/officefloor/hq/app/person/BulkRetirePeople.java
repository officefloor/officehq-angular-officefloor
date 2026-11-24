package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/people/bulk-retire: retire the selected people from a date together, by the signed-in
 * user. They are taken in list order, each exactly as the row's retire does, with the same PERSON_RETIRED and rollup
 * audit lines. A viewer retires no one (0).
 */
public class BulkRetirePeople {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody BulkRetireRequest request,
            SheetStore sheets, PersonStore store, SettingsStore roles, Audit audit, Rollup rollup,
            ObjectResponse<BulkRetired> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        Set<Long> selected = new HashSet<>();
        if (request.personIds() != null) for (Long id : request.personIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidPersonException("Select the people to retire.");
        // A viewer may retire no one: every selected person is skipped and nothing is written.
        if (roles.viewer(sheet, user)) {
            response.send(new BulkRetired(0, List.of()));
            return;
        }
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        String raw = request.date() == null ? "" : request.date().trim();
        LocalDate from;
        if (raw.isEmpty()) {
            from = today;
        } else {
            try {
                from = LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
            }
        }
        List<Person> ordered = new ArrayList<>();
        for (Person p : store.list(sheet)) if (selected.contains(p.id())) ordered.add(p);
        if (ordered.size() != selected.size()) throw new InvalidPersonException("No such person on this sheet.");
        List<Person> retired = new ArrayList<>();
        for (Person p : ordered) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person saved = store.retire(sheet, p.id(), from);
            if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
            audit.change("PERSON_RETIRED", sheet, user, "name=" + saved.name(), "from=" + saved.retiredFrom());
            rollup.audit(sheet, user, before);
            retired.add(saved);
        }
        response.send(new BulkRetired(retired.size(), retired));
    }
}
