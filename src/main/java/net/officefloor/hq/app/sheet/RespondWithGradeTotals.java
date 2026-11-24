package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Respond with the sheet's summary due-total per grade, as its summary shows it: the due-totals of
 *  the people on the grade who are not retired, skipping n/a. A sheet never used is not created:
 *  it answers exists=false. Reads only. */
public class RespondWithGradeTotals {

    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            PatronRepository patrons, net.officefloor.hq.app.history.SheetHistories histories,
            jakarta.servlet.http.HttpServletRequest http, ObjectResponse<GradeTotalsResponse> response) {
        String id = sheetId.trim();
        Sheet sheet = id.isEmpty() ? null : sheets.findById(id).orElse(null);
        if (sheet == null) {
            response.send(new GradeTotalsResponse(false, Map.of()));
            return;
        }
        java.time.LocalDate preview = PreviewDate.of(http);
        List<Person> persons = people.findBySheetIdOrderByPositionAscIdAsc(id);
        SheetResponse shown = preview != null ? SheetResponse.of(histories.preview(sheet, preview), "")
                : SheetResponse.from(sheet, persons, claims.findBySheetIdOrderByListedDescIdDesc(id),
                rates.findInForce(id), statements.findBySheetIdOrderByIdAsc(id),
                periods.findBySheetIdOrderByFromAsc(id), List.of(), patrons.findBySheetIdOrderByIdAsc(id));
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        for (PersonResponse p : shown.people()) {
            if ("yes".equals(p.retired()) || p.grade() == null) {
                continue;
            }
            BigDecimal due = "n/a".equals(p.dueTotal()) ? BigDecimal.ZERO : new BigDecimal(p.dueTotal().trim());
            sums.merge(p.grade(), due, BigDecimal::add);
        }
        Map<String, String> totals = new LinkedHashMap<>();
        sums.forEach((g, v) -> totals.put(g, v.setScale(2, RoundingMode.HALF_UP).toPlainString()));
        response.send(new GradeTotalsResponse(true, totals));
    }
}
