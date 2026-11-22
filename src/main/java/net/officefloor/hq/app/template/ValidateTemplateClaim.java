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

/**
 * A claim from a template is the claim form submitted with the template's amount and note as they are now, and no
 * date: it is checked by every rule of the claim form, and then added as the form adds it.
 */
public class ValidateTemplateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody TemplateClaimRequest request,
            SettingsRepository settings, SheetRepository sheets, TemplateRepository templates, Out<ClaimChange> out)
            throws InvalidClaimException {
        TemplateClaimRequest r = request == null ? new TemplateClaimRequest(null, null) : request;
        String id = sheetId == null ? "" : sheetId.trim();
        String name = r.template() == null ? "" : r.template().trim();
        if (name.isEmpty()) {
            throw new InvalidClaimException("Choose a template");
        }
        ClaimTemplate template = templates.find(id, name)
                .orElseThrow(() -> new InvalidClaimException("There is no template " + name));
        if (settings.isViewer(id, r.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(ClaimRules.check(id, new ClaimRequest(r.user(), template.amount().toPlainString(), "", template.note(),
                "", "", ""), sheets));
    }
}
