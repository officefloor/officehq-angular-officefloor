package net.officefloor.hq.app.template;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's claim templates, in the order first saved. */
public class ListTemplates {
    public void list(@PathVariable("sheetId") String sheetId, TemplateRepository templates,
            ObjectResponse<List<TemplateResponse>> response) {
        response.send(templates.list(sheetId == null ? "" : sheetId.trim()).stream().map(TemplateResponse::from).toList());
    }
}
