package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** After the next fiscal year's periods are made: add each person's open figure to their carried figure
 *  for the new year's first period, only when this rollover made it so a year is never carried twice
 *  (OPENING_SET name= period= amount=), then write
 *  ROLLOVER fy=&lt;old FY&gt; periods=&lt;made&gt;. The rollover is kept,
 *  with the periods it made and the openings it set, so it can be undone. */
public class ApplyRollover {

    public void apply(@Val RolloverYear old, @Val FiscalYear next, @Val RolloverOpenings openings,
            @Val GeneratePeriodsResult result, @Val Sheet sheet, PeriodRepository periods, RolloverRepository rollovers, Audit audit,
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
    }
}
