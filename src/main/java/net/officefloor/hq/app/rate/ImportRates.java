package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/rates/import: set every imported rate, in order, exactly as the rate
 * form would (replacing a rate for the same grade and from-date, audited and rolled up the same).
 * Every line was checked first: when any is refused, nothing is written.
 */
public class ImportRates {
    public void importRates(@PathVariable("sheetId") String sheetId, @Val RateImportLines lines, RateStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<RateImportResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        List<Rate> done = new ArrayList<>();
        for (RateFields fields : lines.rates()) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Rate saved = store.set(sheet, fields);
            audit.record(RateRules.audited(sheet, by, saved));
            rollup.report(sheet, by, before);
            done.add(saved);
        }
        response.send(new RateImportResult(done.size(), done));
    }
}
