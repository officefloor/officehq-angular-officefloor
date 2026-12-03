package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a template before anything is written: a name, and an amount and note the claim form would take. */
public class ValidateTemplate {
    public void validate(@RequestBody TemplateRequest request, Out<ClaimTemplate> template)
            throws InvalidSheetRequestException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a template name.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetRequestException("Enter a template name of at most 200 characters.");
        }
        ClaimFields fields = ClaimRules.check(new ClaimRequest(request.amount(), "", request.note()));
        template.set(new ClaimTemplate(name, fields.amount().toPlainString(), fields.note()));
    }
}
