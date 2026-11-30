package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.TemplateRepository;
import net.officefloor.hq.app.settings.TemplateResponse;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A claim from a template: the template's amount and note as they stand now, no date (the default date of
 * a new claim), and nothing else — then every rule of the claim form applies as it builds.
 */
public class ValidateTemplateClaim {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            TemplateRepository templates, @RequestBody @Valid TemplateClaimRequest request, Out<ValidClaim> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.template() == null ? "" : request.template().trim();
        if (name.isEmpty()) {
            throw new InvalidClaimException("Choose a template.");
        }
        TemplateResponse template = templates.find(sheetId.trim(), name)
                .orElseThrow(() -> new InvalidClaimException("There is no template " + name + "."));
        body.set(new ValidClaim(request.user().trim(), ClaimAmount.parse(template.amount()), null, template.note(),
                null, null, null, false));
    }
}
