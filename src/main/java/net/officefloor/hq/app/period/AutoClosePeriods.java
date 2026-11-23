package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Comparator;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Once the sheet's today is set: with grace days set, close every open period whose to-date plus the
 *  grace days is before the new today, in order of their to-dates, exactly as a close by hand would,
 *  each recorded as PERIOD_CLOSED with auto=yes. */
public class AutoClosePeriods {

    public void autoClose(@Val Sheet sheet, SheetRepository sheets, PeriodRepository periods, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, Audit audit,
            HttpServletRequest http) {
        Integer grace = sheet.getGraceDays();
        if (grace == null) {
            return;
        }
        sheets.flush(); // the new today is written before any period closes
        periods.lockSheet(sheet.getId());
        var all = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        var due = all.stream().filter(p -> !p.isClosed() && p.getTo().plusDays(grace).isBefore(sheet.getToday()))
                .sorted(Comparator.comparing(Period::getTo).thenComparing(Period::getFrom))
                .toList();
        String user = Audit.user(http);
        for (Period period : due) {
            ClosePeriod.closeNow(period, sheet, all, periods, people, claims, rates, statements);
            periods.flush();
            audit.change("PERIOD_CLOSED", sheet.getId(), user, "period=" + period.getName(),
                    "total=" + period.getClosedTotal().setScale(2).toPlainString(), "auto=yes");
        }
    }
}
