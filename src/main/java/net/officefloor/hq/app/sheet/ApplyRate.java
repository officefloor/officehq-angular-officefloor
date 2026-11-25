package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores (or replaces) the validated rate for its grade and from-date (creating the sheet when never loaded) and publishes the sheet. */
public class ApplyRate {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRate rate,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        Sheet before = repository.find(id);
        repository.setRate(id, rate.grade(), rate.rate(), rate.from(), rate.to());
        audit.rateSet(id, user, rate.grade(), rate.rate(), rate.from(), rate.to());
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
