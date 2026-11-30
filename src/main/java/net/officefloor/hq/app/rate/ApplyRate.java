package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyRate {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRate request, SheetRepository sheets,
            RateRepository rates, Audit audit, Out<RateResponse> rate) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        RateResponse set = rates.set(id, request.grade(), request.rate(), request.from());
        if (set.from() == null) {
            audit.change("RATE_SET", id, request.user(), "grade=" + set.grade(), "rate=" + set.rate());
        } else {
            audit.change("RATE_SET", id, request.user(), "grade=" + set.grade(), "rate=" + set.rate(),
                    "from=" + set.from());
        }
        rate.set(set);
    }
}
