package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/bulk-hold: add a hold on each selected person, in list order (the
 * order they were added), from the from-date (blank: the sheet's today) to the optional to-date, exactly
 * as the row's hold does, each audited and rolled up as a single hold is. The dates are checked first:
 * when invalid, or nobody is selected, nothing is written. Refused on an archived sheet; for a viewer it
 * holds nobody (a count of 0), writing nothing.
 */
public class BulkHoldPeople {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void hold(@PathVariable("sheetId") String sheetId, @RequestBody BulkHoldRequest request,
            PersonStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            Rollup rollup, SettingsStore settings, ObjectResponse<BulkHoldResult> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (settings.isArchived(sheet)) {
            throw new InvalidSheetRequestException("The sheet is archived: nothing on it can be changed.");
        }
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.ids() != null) {
            for (Long id : request.ids()) {
                if (id != null) ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidSheetRequestException("Select at least one person.");
        }
        LocalDate fromGiven = date(request.from());
        LocalDate to = date(request.to());
        LocalDate from = fromGiven != null ? fromGiven : sheets.today(sheet);
        if (to != null && to.isBefore(from)) {
            throw new InvalidSheetRequestException(HoldPerson.TO_BEFORE_FROM);
        }
        List<Person> found = new ArrayList<>();
        for (Person p : store.list(sheet)) {
            if (ids.contains(p.id())) found.add(p);
        }
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        // a viewer holds nobody: the bulk hold answers that none was held, writing nothing
        if (settings.isViewer(sheet, by)) {
            response.send(new BulkHoldResult(0, List.of()));
            return;
        }
        List<Person> held = new ArrayList<>();
        for (Person p : found) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person changed = store.addHold(sheet, p.id(), from, to);
            if (changed == null) continue;
            audit.record("PERSON_HELD sheet=" + sheet + " by=" + by + " name=" + changed.name() + " from=" + from);
            rollup.report(sheet, by, before);
            held.add(changed);
        }
        response.send(new BulkHoldResult(held.size(), held));
    }

    private static LocalDate date(String value) throws InvalidSheetRequestException {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
    }
}
