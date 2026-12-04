package net.officefloor.hq.app.period;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/periods/generate-quarters: the four calendar quarters of the year, named
 * yyyy-Q1 to yyyy-Q4 and running from the first day of the quarter's first month to the last day of its
 * third; a quarter whose name is taken or whose days overlap a period is left out. Each made period is
 * audited.
 */
public class GenerateQuarters {
    public void generate(@PathVariable("sheetId") String sheetId, @Val QuarterYear year, PeriodStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<GenerateResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        store.lockSheet(sheet);
        List<Period> made = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            YearMonth first = YearMonth.of(year.year(), (q - 1) * 3 + 1);
            PeriodFields quarter = new PeriodFields(year.year() + "-Q" + q, first.atDay(1),
                    first.plusMonths(2).atEndOfMonth());
            if (store.clashes(sheet, quarter) != null) {
                continue;
            }
            Period added = store.insert(sheet, quarter);
            audit.record("PERIOD_ADDED sheet=" + sheet + " by=" + by + " period=" + added.name()
                    + " from=" + added.from() + " to=" + added.to());
            made.add(added);
        }
        response.send(new GenerateResult(made.size(), made));
    }
}
