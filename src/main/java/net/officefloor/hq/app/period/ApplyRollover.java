package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** After the next fiscal year's periods are made: add each person's open figure to their carried figure
 *  for the new year's first period, only when this rollover made it so a year is never carried twice
 *  (OPENING_SET name= period= amount=), then write
 *  ROLLOVER fy=&lt;old FY&gt; periods=&lt;made&gt;. Then every period of the old year still open is
 *  soft-closed, in start-date order, as a soft close would (PERIOD_SOFT_CLOSED period= total=). The rollover is kept,
 *  with the periods it made and the openings it set, so it can be undone. */
public class ApplyRollover {

    public void apply(@Val RolloverYear old, @Val FiscalYear next, @Val RolloverOpenings openings,
            @Val GeneratePeriodsResult result, @Val Sheet sheet, PeriodRepository periods, RolloverRepository rollovers, Audit audit,
            PersonRepository people, ClaimRepository claims, RateRepository rates, StatementRepository statements,
            HttpServletRequest http) {
        String user = Audit.user(http);
        Rollover rollover = new Rollover(sheet.getId(), old.name(), user, sheet.getToday(), result.ids());
        String nextName = "FY" + next.year();
        Period first = periods.findBySheetIdOrderByFromAsc(sheet.getId()).stream()
                .filter(p -> nextName.equals(sheet.fiscalYearOf(p.getFrom()))).findFirst()
                .filter(p -> result.ids().contains(p.getId())).orElse(null); // carried only into a period it made
        if (first != null) {
            for (RolloverOpenings.Opening o : openings.openings()) {
                first.addOpening(o.personId(), o.amount());
                rollover.addOpening(first.getId(), o.personId(), o.amount());
                periods.save(first);
                periods.flush();
                audit.change("OPENING_SET", sheet.getId(), user, "name=" + o.name(), "period=" + first.getName(),
                        "amount=" + o.amount().setScale(2).toPlainString());
            }
        }
        rollovers.save(rollover);
        rollovers.flush();
        audit.change("ROLLOVER", sheet.getId(), user, "fy=" + old.name(), "periods=" + result.made());
        var all = periods.findBySheetIdOrderByFromAsc(sheet.getId());
        for (Period p : all) {
            if (p.isClosed() || !old.name().equals(sheet.fiscalYearOf(p.getFrom()))) {
                continue;
            }
            ClosePeriod.fixNow(p, true, sheet, all, periods, people, claims, rates, statements);
            periods.flush();
            audit.change("PERIOD_SOFT_CLOSED", sheet.getId(), user, "period=" + p.getName(),
                    "total=" + p.getClosedTotal().setScale(2).toPlainString());
        }
    }
}
