package net.officefloor.hq.app.template;

import net.officefloor.hq.app.claim.ClaimChange;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a claim template: a non-blank name, and an amount and note the claim form accepts. */
public class ValidateTemplate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<TemplateChange> out) throws InvalidClaimException {
        TemplateRequest r = request == null ? new TemplateRequest(null, null, null, null) : request;
        ClaimChange claim = ClaimRules.check(sheetId, new ClaimRequest(r.user(), r.amount(), "", r.note(), "", "", ""), sheets);
        String name = r.name() == null ? "" : r.name().trim();
        if (name.isEmpty()) {
            throw new InvalidClaimException("A template needs a name");
        }
        if (name.length() > 200) {
            throw new InvalidClaimException("A template name is at most 200 characters");
        }
        if (settings.isViewer(claim.sheetId(), claim.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(claim.sheetId())) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(new TemplateChange(claim.sheetId(), claim.user(), name, claim.amount(), claim.note()));
    }
}
