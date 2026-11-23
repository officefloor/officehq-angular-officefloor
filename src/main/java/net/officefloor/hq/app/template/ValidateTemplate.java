package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimInput;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.setting.InvalidSettingException;
import net.officefloor.hq.app.sheet.ClaimTemplate;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the template and refuse a blank name, or an amount (with the note) the claim form would refuse,
 *  before anything is loaded or written. */
public class ValidateTemplate {

    public void validate(@RequestBody TemplateRequest request, Out<ClaimTemplate> body) throws InvalidSettingException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("Give the template a name.");
        }
        if (name.length() > 255) {
            throw new InvalidSettingException("A template name is at most 255 characters.");
        }
        ClaimInput input;
        try {
            input = ClaimChecks.check(new ClaimRequest(request.amount(), "", request.note(), "", "", ""));
        } catch (InvalidClaimException e) {
            throw new InvalidSettingException(e.getMessage());
        }
        body.set(new ClaimTemplate(name, input.amount(), input.note()));
    }
}
