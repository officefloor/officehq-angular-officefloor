package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the imported text from the body (empty when it has none). */
public class ValidatePeopleImport {
    public void validate(@RequestBody PeopleImportRequest request, Out<PeopleImportRequest> body) {
        body.set(request == null || request.text() == null ? new PeopleImportRequest("") : request);
    }
}
