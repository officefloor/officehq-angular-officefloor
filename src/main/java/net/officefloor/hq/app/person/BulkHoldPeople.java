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
 * POST /api/sheets/{sheetId}/people/bulk-hold: hold the selected people together from a from-date to an optional
 * to-date, by the signed-in user. They are taken in list order, each exactly as the row's hold does, with the same
 * PERSON_HELD and rollup audit lines. A viewer holds no one (0).
 */
public class BulkHoldPeople {
    public void hold(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            SheetStore sheets, PersonStore store, SettingsStore roles, Audit audit, Rollup rollup,
            ObjectResponse<BulkHeld> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        Set<Long> selected = new HashSet<>();
        if (request.personIds() != null) for (Long id : request.personIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidPersonException("Select the people to hold.");
        // A viewer may hold no one: every selected person is skipped and nothing is written.
        if (roles.viewer(sheet, user)) {
            response.send(new BulkHeld(0, List.of()));
            return;
        }
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        String rawFrom = request.from() == null ? "" : request.from().trim();
        String rawTo = request.to() == null ? "" : request.to().trim();
        LocalDate from;
        LocalDate to;
        try {
            from = rawFrom.isEmpty() ? today : LocalDate.parse(rawFrom);
            to = rawTo.isEmpty() ? null : LocalDate.parse(rawTo);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("Enter a date as yyyy-mm-dd.");
        }
        if (to != null && to.isBefore(from))
            throw new InvalidPersonException("The to-date cannot be before the from-date.");
        List<Person> ordered = new ArrayList<>();
        for (Person p : store.list(sheet)) if (selected.contains(p.id())) ordered.add(p);
        if (ordered.size() != selected.size()) throw new InvalidPersonException("No such person on this sheet.");
        List<Person> held = new ArrayList<>();
        for (Person p : ordered) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person saved = store.addHold(sheet, p.id(), from, to, user);
            if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
            audit.change("PERSON_HELD", sheet, user, "name=" + saved.name(), "from=" + from);
            rollup.audit(sheet, user, before);
            held.add(saved);
        }
        response.send(new BulkHeld(held.size(), held));
    }
}
