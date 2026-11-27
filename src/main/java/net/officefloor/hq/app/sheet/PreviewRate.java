package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Preview a candidate rate for a grade: how many OPEN and PENDING claims of people on that grade (on each
 * claim's date) would show a different due were the rate to apply to the grade on every date, and the sum of
 * the differences. A bad grade or rate is refused. Nothing is saved and nothing is audited.
 */
public class PreviewRate {
    public void preview(@PathVariable("sheetId") String sheetId, @RequestBody RateRequest request, SheetStore store,
            ObjectResponse<RatePreviewResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String grade = Rates.grade(request, store, id);
        BigDecimal rate = Rates.rate(request);
        store.ensure(id);
        SheetStore.RatePreview preview = store.ratePreview(id, grade, rate);
        response.send(new RatePreviewResponse(preview.count(), preview.diff().toPlainString()));
    }
}
