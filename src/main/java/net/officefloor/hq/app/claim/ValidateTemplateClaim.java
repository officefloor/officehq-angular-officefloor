package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.hq.app.template.TemplateRepository;
import net.officefloor.hq.app.template.TemplateResponse;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a claim from a template: the template is read as it is stored now, and its amount
 * and note go through every rule of the claim form as a claim with no date. Publishes the checked claim.
 */
public class ValidateTemplateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateClaimRequest request,
            SettingRepository settings, ClaimRepository repository, TemplateRepository templates,
            Out<ValidClaim> body) throws InvalidClaimException {
        String user = request == null ? null : request.user();
        ViewerGuard.refuse(settings, sheetId, user, InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.template() == null ? "" : request.template().trim();
        if (name.isEmpty()) {
            throw new InvalidClaimException("Choose a template.");
        }
        TemplateResponse template = templates.find(id, name)
                .orElseThrow(() -> new InvalidClaimException("That template is not on this sheet."));
        body.set(ValidateClaim.check(sheetId,
                new ClaimRequest(user, template.amount(), "", template.note(), "", "", ""), repository));
    }
}
