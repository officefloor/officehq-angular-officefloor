package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Respond with the sheet's consolidated figures: the sheet and every sheet descending from it (a
 *  sheet's children are the sheets naming it as their parent), each taken as the store holds it now
 *  and as that sheet shows it. A sheet never loaded has nothing on it. Reads only. */
public class RespondWithConsolidated {

    public void respond(@PathVariable("sheetId") String sheetId, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, PeriodRepository periods,
            PatronRepository patrons, ObjectResponse<ConsolidatedResponse> response) {
        int count = 0;
        BigDecimal due = BigDecimal.ZERO;
        BigDecimal overdue = BigDecimal.ZERO;
        Set<String> seen = new HashSet<>();
        Deque<Sheet> todo = new ArrayDeque<>();
        sheets.findById(sheetId.trim()).ifPresent(todo::add);
        while (!todo.isEmpty()) {
            Sheet sheet = todo.poll();
            if (!seen.add(sheet.getId())) {
                continue;
            }
            String id = sheet.getId();
            SheetResponse shown = SheetResponse.from(sheet, people.findBySheetIdOrderByPositionAscIdAsc(id),
                    claims.findBySheetIdOrderByListedDescIdDesc(id), rates.findInForce(id),
                    statements.findBySheetIdOrderByIdAsc(id), periods.findBySheetIdOrderByFromAsc(id), List.of(),
                    patrons.findBySheetIdOrderByIdAsc(id));
            count += shown.people().size();
            due = due.add(amount(shown.dueTotal()));
            overdue = overdue.add(amount(shown.overdueTotal()));
            todo.addAll(sheets.findByParentOrderByIdAsc(id));
        }
        response.send(new ConsolidatedResponse(count, due.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                overdue.setScale(2, RoundingMode.HALF_UP).toPlainString()));
    }

    private static BigDecimal amount(String shown) {
        try {
            return shown == null || shown.isBlank() ? BigDecimal.ZERO : new BigDecimal(shown.trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO; // a figure shown as n/a adds nothing
        }
    }
}
