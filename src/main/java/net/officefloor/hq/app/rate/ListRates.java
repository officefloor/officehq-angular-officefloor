package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's rates, by grade. */
public class ListRates {
    public void list(@PathVariable("sheetId") String sheetId, RateRepository rates,
            ObjectResponse<List<RateResponse>> response) throws InvalidSheetException {
        response.send(rates.list(SheetIds.id(sheetId)));
    }
}
