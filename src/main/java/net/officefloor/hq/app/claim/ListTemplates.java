package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/templates: the sheet's claim templates, by name. */
public class ListTemplates {
    public void list(@PathVariable("sheetId") String sheetId, TemplateStore store,
            ObjectResponse<List<ClaimTemplate>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
