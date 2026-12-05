package net.officefloor.hq.app.template;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the template just saved. */
public class RespondWithTemplateSaved {
    public void respond(@Parameter Template t, ObjectResponse<ResponseEntity<TemplateResponse>> response) {
        response.send(new ResponseEntity<>(TemplateResponse.from(t), HttpStatus.CREATED));
    }
}
