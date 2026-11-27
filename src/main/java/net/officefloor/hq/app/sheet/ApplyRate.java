package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Set the rate for a grade and from-date on a sheet, replacing any rate it had for that from-date. An unknown grade or a bad rate is refused and nothing changes. */
public class ApplyRate {
    public void apply(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String grade = Rates.grade(request, store, id);
        BigDecimal rate = Rates.rate(request);
        LocalDate from = Rates.from(request);
        LocalDate to = Rates.to(request, from);
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        store.setRate(id, grade, from, to, rate);
        String line = AuditLines.line("RATE_SET", id, user, "grade=" + grade, "rate=" + rate.toPlainString());
        if (from != null) {
            line += " from=" + from;
        }
        if (to != null) {
            line += " to=" + to;
        }
        audit.record(line);
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
