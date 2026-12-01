package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Sets every imported rate in order, exactly as the rate form would set each. */
public class ApplyRateImport {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRateImport request, SheetRepository sheets,
            RateRepository rates, Audit audit, Rollup rollup, Out<RateImportResponse> result)
            throws SheetNotFoundException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        List<RateResponse> set = new ArrayList<>();
        for (ValidRate r : request.rates()) {
            set.add(ApplyRate.set(id, r, sheets, rates, audit, rollup));
        }
        result.set(new RateImportResponse(set.size(), set));
    }
}
