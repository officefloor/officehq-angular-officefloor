package net.officefloor.hq.app.template;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the saved template. */
public class RespondWithTemplate {
    public void respond(@Val ValidTemplate template, ObjectResponse<TemplateResponse> response) {
        response.send(new TemplateResponse(template.name(), template.amount().toPlainString(), template.note()));
    }
}
