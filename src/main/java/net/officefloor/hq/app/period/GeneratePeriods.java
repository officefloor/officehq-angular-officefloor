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
 * POST /api/sheets/{sheetId}/periods/generate: one period per calendar month from the from-date's month
 * to the to-date's month, named yyyy-mm and running from the first to the last day of its month; a month
 * whose name is taken or whose days overlap a period is left out. Each made period is audited.
 */
public class GeneratePeriods {
    public void generate(@PathVariable("sheetId") String sheetId, @Val GenerateFields fields, PeriodStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<GenerateResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        store.lockSheet(sheet);
        List<Period> made = new ArrayList<>();
        YearMonth last = YearMonth.from(fields.to());
        for (YearMonth m = YearMonth.from(fields.from()); !m.isAfter(last); m = m.plusMonths(1)) {
            PeriodFields month = new PeriodFields(m.toString(), m.atDay(1), m.atEndOfMonth());
            if (store.clashes(sheet, month) != null) {
                continue;
            }
            Period added = store.insert(sheet, month);
            audit.record("PERIOD_ADDED sheet=" + sheet + " by=" + by + " period=" + added.name()
                    + " from=" + added.from() + " to=" + added.to());
            made.add(added);
        }
        response.send(new GenerateResult(made.size(), made));
    }
}
