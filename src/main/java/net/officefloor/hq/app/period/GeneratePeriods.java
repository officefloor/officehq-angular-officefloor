package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Generate one period per calendar month from the from-date's month to the to-date's month, each running
 * from the first to the last day of its month and named yyyy-mm. A month whose name is already a period,
 * or whose days overlap a period of the sheet, is left out; the others are still made. A to-date before
 * the from-date is refused and writes nothing.
 */
public class GeneratePeriods {
    /** At most this many months in one generate. */
    private static final int MAX_MONTHS = 1200;

    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GeneratePeriodsRequest request,
            SheetRepository sheets, PeriodRepository periods, Audit audit, SettingRepository settings,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate from = date(request.from(), "from", today);
        LocalDate to = date(request.to(), "to", today);
        if (from.isAfter(to)) throw new InvalidSheetException("The to-date must be on or after the from-date.");
        YearMonth first = YearMonth.from(from);
        YearMonth last = YearMonth.from(to);
        if (first.plusMonths(MAX_MONTHS).isBefore(last))
            throw new InvalidSheetException("Generate at most " + MAX_MONTHS + " months at once.");
        List<PeriodResponse> made = makeMonths(id, by, first, last, periods, audit);
        response.send(new GeneratePeriodsResponse(made.size(), made));
    }

    /**
     * Make one period per calendar month from first to last (inclusive), named yyyy-mm, leaving out a
     * month whose name is taken or whose days overlap a period of the sheet; the periods made, earliest first.
     */
    static List<PeriodResponse> makeMonths(String id, String by, YearMonth first, YearMonth last,
            PeriodRepository periods, Audit audit) {
        periods.lockSheet(id);
        List<PeriodResponse> made = new ArrayList<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            String name = m.toString();
            LocalDate start = m.atDay(1);
            LocalDate end = m.atEndOfMonth();
            if (periods.nameTaken(id, name) || periods.overlapping(id, start, end) != null) continue;
            periods.add(id, name, start, end);
            audit.record("PERIOD_ADDED sheet=" + id + " by=" + by + " period=" + name + " from=" + start + " to=" + end);
            made.add(new PeriodResponse(name, start.toString(), end.toString(), false, null, Map.of()));
        }
        return made;
    }

    private static LocalDate date(String raw, String which, LocalDate today) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return today;
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the " + which + "-date as yyyy-mm-dd.");
        }
    }
}
