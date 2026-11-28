package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's rates, by grade, then its ancestors' (tagged by level). */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history, RateRepository rates,
            ObjectResponse<List<RateResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> rates.effective(id), jdbc -> new RateRepository(jdbc).effective(id)));
    }
}
