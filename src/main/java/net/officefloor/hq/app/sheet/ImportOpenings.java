package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Paste opening balances: lines of name,period,amount (blank lines are skipped). The name is a person on the sheet by
 * name or alias, the period a period on the sheet, the amount two decimals, 0.00 or more. Every line is checked first:
 * if any fails, nothing is added. Otherwise each line adds its amount to the person's carried figure for the period
 * (OPENING_SET). Responds with the sheet and how many lines went through.
 */
public class ImportOpenings {
    private record Line(long personId, String name, String period, BigDecimal amount) {
    }

    public void importOpenings(@PathVariable("sheetId") String sheetId, @RequestBody ImportOpeningsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<ImportOpeningsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.text() == null ? "" : request.text();
        store.ensure(id);
        synchronized (store) {
            List<Period> periods = store.periods(id);
            List<Line> lines = new ArrayList<>();
            int n = 0;
            for (String raw : text.split("\\r?\\n", -1)) {
                n++;
                if (raw.isBlank()) {
                    continue;
                }
                String[] parts = raw.split(",", -1);
                if (parts.length != 3) {
                    throw new InvalidSheetException("Line " + n + ": a line must be name,period,amount.");
                }
                String name = parts[0].strip();
                Long personId = name.isEmpty() ? null : store.personIdByName(id, name);
                if (personId == null) {
                    throw new InvalidSheetException("Line " + n + ": no person " + name + " on the sheet.");
                }
                String period = parts[1].strip();
                if (periods.stream().noneMatch(p -> p.name().equals(period))) {
                    throw new InvalidSheetException("Line " + n + ": no period " + period + " on the sheet.");
                }
                String amount = parts[2].strip();
                if (!amount.matches("\\d{1,12}\\.\\d{2}")) {
                    throw new InvalidSheetException("Line " + n + ": the amount must be 0.00 or more, two decimals.");
                }
                lines.add(new Line(personId, store.personName(id, personId), period, new BigDecimal(amount)));
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of name,period,amount.");
            }
            for (Line l : lines) {
                store.addOpening(id, l.personId(), l.period(), l.amount());
                audit.record(AuditLines.line("OPENING_SET", id, user, "name=" + l.name(), "period=" + l.period(),
                        "amount=" + l.amount().toPlainString()));
            }
            response.send(new ImportOpeningsResponse(SheetResponse.of(id, store), lines.size()));
        }
    }
}
