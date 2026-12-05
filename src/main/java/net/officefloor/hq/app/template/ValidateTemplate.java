package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimFieldsCheck;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the template, its name trimmed; refuses a blank name, and an amount or note the claim form would refuse
 * (a template's claim names no claim it corrects, so a negative amount is refused).
 */
public class ValidateTemplate {
    public void validate(@RequestBody(required = false) TemplateRequest request, Out<Template> body)
            throws InvalidTemplateException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidTemplateException("A template's name cannot be blank.");
        if (name.length() > 200) throw new InvalidTemplateException("A template's name is at most 200 characters.");
        ValidClaim fields;
        try {
            fields = ClaimFieldsCheck.check(request.amount(), null, request.note());
        } catch (InvalidClaimException e) {
            throw new InvalidTemplateException(e.getMessage());
        }
        body.set(new Template(null, name, fields.amountCents(), fields.note()));
    }
}
