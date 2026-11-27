package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * A steward rolls a fiscal year over: the next fiscal year's twelve monthly periods are generated exactly as the
 * fiscal year generator does, then each person's open figure at the end of the old year's last period (the dues of
 * their claims that count, belonging to a period of the old year, OPEN or PENDING at that period's end) is added to
 * their carried figure for the new year's first period (OPENING_SET), and ROLLOVER fy=&lt;old FY&gt; periods=&lt;made&gt;
 * is written. A year that is not four digits, a year with no periods, or anyone but a steward is refused and nothing
 * changes. Responds with the sheet and how many periods were made.
 */
public class Rollover {
    public void rollover(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GeneratePeriodsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String by = user == null ? "" : user.trim();
        if (by.isEmpty() || !"steward".equals(store.role(id, by))) {
            throw new InvalidSheetException("Only a steward can roll the year over.");
        }
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("\\d{4}") || Integer.parseInt(text) < 1 || Integer.parseInt(text) >= 9999) {
            throw new InvalidSheetException("The fiscal year must be a year (yyyy).");
        }
        int year = Integer.parseInt(text);
        store.ensure(id);
        synchronized (store) {
            int startMonth = store.fiscalStartMonth(id);
            String fy = "FY" + year;
            List<Period> old = store.periods(id).stream()
                    .filter(p -> fy.equals(FiscalYears.name(p.from(), startMonth))).toList();
            if (old.isEmpty()) {
                throw new InvalidSheetException(fy + " has no periods to roll over.");
            }
            Period last = old.stream().max(Comparator.comparing(Period::to)).orElseThrow();
            Set<String> names = old.stream().map(Period::name).collect(Collectors.toSet());
            Map<Long, BigDecimal> open = SheetResponse.openAtEnd(id, store, names, last.to());

            YearMonth first = FiscalYears.first(year + 1, startMonth);
            int made = GeneratePeriods.make(id, user, store, audit, first, first.plusMonths(11));

            String next = "FY" + (year + 1);
            Period opening = store.periods(id).stream()
                    .filter(p -> next.equals(FiscalYears.name(p.from(), startMonth)))
                    .min(Comparator.comparing(Period::from)).orElse(null);
            if (opening != null) {
                for (Map.Entry<Long, BigDecimal> e : open.entrySet()) {
                    if (e.getValue().signum() <= 0) {
                        continue;
                    }
                    store.addOpening(id, e.getKey(), opening.name(), e.getValue());
                    audit.record(AuditLines.line("OPENING_SET", id, user, "name=" + store.personName(id, e.getKey()),
                            "period=" + opening.name(), "amount=" + e.getValue().toPlainString()));
                }
            }
            audit.record(AuditLines.line("ROLLOVER", id, user, "fy=" + fy, "periods=" + made));
            response.send(new GeneratePeriodsResponse(SheetResponse.of(id, store), made));
        }
    }
}
