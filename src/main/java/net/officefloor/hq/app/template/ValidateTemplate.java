package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a save of a claim template before anything is written: a signed-in user, a loaded sheet, a
 * name that is not blank, and an amount and note the claim form would accept (as a claim with no date).
 */
public class ValidateTemplate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateRequest request,
            SettingRepository settings, ClaimRepository claims, Out<ValidTemplate> template)
            throws InvalidTemplateException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        // The name goes into one audit field and a data-testid, so it is kept to one line with single spaces.
        String name = request == null || request.name() == null ? "" : request.name().trim().replaceAll("\\s+", " ");
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidTemplateException("Sign in first.");
        }
        if (id.isEmpty() || !claims.sheetExists(id)) {
            throw new InvalidTemplateException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidTemplateException::new);
        if (name.isEmpty()) {
            throw new InvalidTemplateException("Enter a template name.");
        }
        if (name.length() > 200) {
            throw new InvalidTemplateException("Keep the template name to 200 characters.");
        }
        ValidClaim claim;
        try {
            claim = ClaimChecks.check(id, new ClaimRequest(by, request.amount(), "", request.note(), "", "", ""), claims);
        } catch (InvalidClaimException e) {
            throw new InvalidTemplateException(e.getMessage());
        }
        template.set(new ValidTemplate(by, id, name, claim.amount(), claim.note()));
    }
}
