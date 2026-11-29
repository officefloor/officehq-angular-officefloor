package net.officefloor.hq.app.template;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the claim templates on the sheet, by name. */
public class ListTemplates {
    public void list(@PathVariable("sheetId") String sheetId, TemplateRepository repository,
            ObjectResponse<List<TemplateResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()));
    }
}
