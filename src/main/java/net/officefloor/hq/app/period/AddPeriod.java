package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a period to the sheet: a name unique on the sheet and a from and to date (inclusive), sharing no
 * day with another period of the sheet. A refused add writes nothing.
 */
public class AddPeriod {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PeriodRequest request,
            SheetRepository sheets, PeriodRepository periods, Audit audit,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a period name.");
        if (name.length() > 200) throw new InvalidSheetException("Enter a period name of at most 200 characters.");
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (from.isAfter(to)) throw new InvalidSheetException("The from-date must be on or before the to-date.");
        Integer cap = cap(request.cap());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        periods.lockSheet(id);
        if (periods.nameTaken(id, name))
            throw new InvalidSheetException("There is already a period named " + name + " on this sheet.");
        String clash = periods.overlapping(id, from, to);
        if (clash != null) throw new InvalidSheetException("The dates overlap period " + clash + ".");
        periods.add(id, name, from, to, cap);
        audit.record("PERIOD_ADDED sheet=" + id + " by=" + by + " period=" + name + " from=" + from + " to=" + to
                + (cap == null ? "" : " cap=" + cap));
        response.send(new PeriodResponse(name, from.toString(), to.toString(), false, null, Map.of(), false, cap));
    }

    /** The cap on open claims per person: a whole number of at least 1, or null when blank. */
    private static Integer cap(String raw) throws InvalidSheetException {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) return null;
        if (!t.matches("\\d{1,9}") || Integer.parseInt(t) < 1)
            throw new InvalidSheetException("Enter the cap as a whole number of at least 1, or leave it blank.");
        return Integer.parseInt(t);
    }

    private static LocalDate date(String raw, String which) throws InvalidSheetException {
        try {
            return LocalDate.parse(raw == null ? "" : raw.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the " + which + "-date as yyyy-mm-dd.");
        }
    }
}
