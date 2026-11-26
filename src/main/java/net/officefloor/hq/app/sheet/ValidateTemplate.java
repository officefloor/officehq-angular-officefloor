package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a claim template: the name is trimmed, not blank, at most 200 characters; the amount and note are
 * checked by the claim form's rules (a claim with no date), so a template only holds what the claim form takes.
 */
public class ValidateTemplate {
    public void validate(@RequestBody TemplateRequest request, Out<ValidTemplate> template)
            throws InvalidTemplateException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidTemplateException("Enter a template name");
        }
        if (name.length() > 200) {
            throw new InvalidTemplateException("A template name is at most 200 characters");
        }
        ValidClaim claim;
        try {
            claim = ClaimRules.check(request.amount(), null, request.note(), null);
        } catch (InvalidClaimException e) {
            throw new InvalidTemplateException(e.getMessage());
        }
        template.set(new ValidTemplate(name, claim.amount(), claim.note()));
    }
}
