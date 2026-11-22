package net.officefloor.hq.app.template;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's templates, after the one just saved. */
public class RespondWithTemplates {
    public void respond(@Val TemplateChange change, TemplateRepository templates, ObjectResponse<List<TemplateResponse>> response) {
        response.send(templates.list(change.sheetId()).stream().map(TemplateResponse::from).toList());
    }
}
