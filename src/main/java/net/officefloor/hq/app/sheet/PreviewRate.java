package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Works out and responds with the preview of the validated rate applied to its grade on every date. Nothing is
 *  written, nor audited. */
public class PreviewRate {
    public void preview(@PathVariable("sheetId") String sheetId, @Val ValidRate rate, SheetRepository repository,
            ObjectResponse<RatePreview> response) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        response.send(repository.ratePreview(id, rate.grade(), rate.rate()));
    }
}
