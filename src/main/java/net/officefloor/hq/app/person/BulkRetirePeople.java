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
 * POST /api/sheets/{sheetId}/people/bulk-retire: retire each selected person, in list order (the order
 * they were added), from the date, exactly as the row's retire does, each audited and rolled up as a
 * single retirement is. The date is checked first: when invalid, or nobody is selected, nothing is
 * written. Refused on an archived sheet; for a viewer it retires nobody (a count of 0), writing nothing.
 */
public class BulkRetirePeople {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody BulkRetireRequest request,
            PersonStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            Rollup rollup, SettingsStore settings, ObjectResponse<BulkRetireResult> response)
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
        String raw = request.from() == null ? "" : request.from().trim();
        LocalDate from;
        if (raw.isEmpty()) {
            from = sheets.today(sheet);
        } else {
            try {
                from = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
            }
        }
        List<Person> found = new ArrayList<>();
        for (Person p : store.list(sheet)) {
            if (ids.contains(p.id())) found.add(p);
        }
        if (found.isEmpty()) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        // a viewer retires nobody: the bulk retire answers that none was retired, writing nothing
        if (settings.isViewer(sheet, by)) {
            response.send(new BulkRetireResult(0, List.of()));
            return;
        }
        List<Person> retired = new ArrayList<>();
        for (Person p : found) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person updated = store.retire(sheet, p.id(), from);
            if (updated == null) continue;
            audit.record("PERSON_RETIRED sheet=" + sheet + " by=" + by + " name=" + updated.name()
                    + " from=" + updated.retiredFrom());
            rollup.report(sheet, by, before);
            retired.add(updated);
        }
        response.send(new BulkRetireResult(retired.size(), retired));
    }
}
