package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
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
 * Generate the four calendar quarters of a year as periods named &lt;yyyy&gt;-Q1 to &lt;yyyy&gt;-Q4, each as
 * the period form would add it: a quarter whose name is taken or whose days overlap a period of the sheet
 * is left out. A year that is not four digits is refused and writes nothing.
 */
public class GenerateQuarters {
    public void generate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateQuartersRequest request,
            SheetRepository sheets, PeriodRepository periods, Audit audit, SettingRepository settings,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        String raw = request.year() == null ? "" : request.year().trim();
        if (!raw.matches("\\d{4}")) throw new InvalidSheetException("Enter the year as yyyy.");
        int year = Integer.parseInt(raw);
        periods.lockSheet(id);
        List<PeriodResponse> made = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            String name = raw + "-Q" + q;
            LocalDate start = YearMonth.of(year, q * 3 - 2).atDay(1);
            LocalDate end = YearMonth.of(year, q * 3).atEndOfMonth();
            if (periods.nameTaken(id, name) || periods.overlapping(id, start, end) != null) continue;
            periods.add(id, name, start, end);
            audit.record("PERIOD_ADDED sheet=" + id + " by=" + by + " period=" + name + " from=" + start + " to=" + end);
            made.add(new PeriodResponse(name, start.toString(), end.toString(), false, null, Map.of()));
        }
        response.send(new GeneratePeriodsResponse(made.size(), made));
    }
}
