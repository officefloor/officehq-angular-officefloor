package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the name of the template a claim is made from; refuse a blank one. */
public class ValidateTemplateClaim {

    public void validate(@RequestBody TemplateClaimRequest request, Out<TemplateClaimRequest> body)
            throws InvalidClaimException {
        if (request == null || request.template() == null || request.template().trim().isEmpty()) {
            throw new InvalidClaimException("Choose a template.");
        }
        body.set(new TemplateClaimRequest(request.template().trim()));
    }
}
