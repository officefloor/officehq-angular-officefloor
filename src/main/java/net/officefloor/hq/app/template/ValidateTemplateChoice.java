package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the name of the template to add a claim from; refuses a blank one. */
public class ValidateTemplateChoice {
    public void validate(@RequestBody(required = false) TemplateChoice request, Out<ValidTemplateChoice> body)
            throws InvalidClaimException {
        String name = request == null || request.template() == null ? "" : request.template().trim();
        if (name.isEmpty()) throw new InvalidClaimException("Choose a template to add a claim from.");
        body.set(new ValidTemplateChoice(name));
    }
}
