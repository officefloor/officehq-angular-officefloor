package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Import lines of grade,rate,from,to, in order (from and to may be absent or blank; blank lines are skipped). Every
 * line is checked first with the rate form's rules: if any fails, nothing is set. Otherwise each line sets its rate
 * exactly as the rate form would, replacing a rate for the same grade and from-date (RATE_SET, then ROLLUP).
 * Responds with the sheet and how many rates were set.
 */
public class ImportRates {
    private record Line(String grade, BigDecimal rate, LocalDate from, LocalDate to) {
    }

    public void importRates(@PathVariable("sheetId") String sheetId, @RequestBody ImportRatesRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<ImportRatesResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.text() == null ? "" : request.text();
        store.ensure(id);
        synchronized (store) {
            List<Line> lines = new ArrayList<>();
            int n = 0;
            for (String raw : text.split("\\r?\\n", -1)) {
                n++;
                if (raw.isBlank()) {
                    continue;
                }
                try {
                    String[] parts = raw.split(",", -1);
                    if (parts.length < 2 || parts.length > 4) {
                        throw new InvalidSheetException("A line must be grade,rate,from,to.");
                    }
                    RateRequest rate = new RateRequest(parts[0], parts[1], parts.length > 2 ? parts[2] : "",
                            parts.length > 3 ? parts[3] : "");
                    String grade = Rates.grade(rate, store, id);
                    BigDecimal value = Rates.rate(rate);
                    LocalDate from = Rates.from(rate);
                    LocalDate to = Rates.to(rate, from);
                    lines.add(new Line(grade, value, from, to));
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + n + ": " + e.getMessage());
                }
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of grade,rate,from,to.");
            }
            for (Line l : lines) {
                Rollup before = Rollup.of(id, store);
                store.setRate(id, l.grade(), l.from(), l.to(), l.rate());
                String line = AuditLines.line("RATE_SET", id, user, "grade=" + l.grade(),
                        "rate=" + l.rate().toPlainString());
                if (l.from() != null) {
                    line += " from=" + l.from();
                }
                if (l.to() != null) {
                    line += " to=" + l.to();
                }
                audit.record(line);
                Rollup.record(before, id, user, store, audit);
            }
            response.send(new ImportRatesResponse(SheetResponse.of(id, store), lines.size()));
        }
    }
}
