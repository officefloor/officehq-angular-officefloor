package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyRate {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRate request, SheetRepository sheets,
            RateRepository rates, Audit audit, Rollup rollup, Out<RateResponse> rate) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        rate.set(set(id, request, sheets, rates, audit, rollup));
    }

    /**
     * Sets one checked rate on an existing sheet, writing RATE_SET and the rollups it changed. A rate with a
     * from-date on or after the sheet's today is forward-only: it applies only to the claims added after it.
     */
    static RateResponse set(String id, ValidRate request, SheetRepository sheets, RateRepository rates, Audit audit,
            Rollup rollup) {
        Rollup.Snapshot before = rollup.take(id);
        java.time.LocalDate today = sheets.today(id).orElse(null);
        boolean forward = request.from() != null && today != null && !request.from().isBefore(today);
        RateResponse set = rates.set(id, request.grade(), request.rate(), request.from(), request.to(), forward);
        java.util.List<String> fields = new java.util.ArrayList<>();
        fields.add("grade=" + set.grade());
        fields.add("rate=" + set.rate());
        if (set.from() != null) {
            fields.add("from=" + set.from());
        }
        if (set.to() != null) {
            fields.add("to=" + set.to());
        }
        audit.change("RATE_SET", id, request.user(), fields.toArray(new String[0]));
        rollup.record(id, request.user(), before);
        return set;
    }
}
