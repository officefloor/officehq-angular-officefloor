package net.officefloor.hq.app.template;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's claim templates (as they stood at the end of the as-of date, when given). */
public class ListClaimTemplates {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            ClaimTemplateRepository templates, ObjectResponse<ClaimTemplatesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new ClaimTemplatesResponse(templates.list(id)),
                jdbc -> new ClaimTemplatesResponse(new ClaimTemplateRepository(jdbc).list(id))));
    }
}
