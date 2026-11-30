package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import net.officefloor.hq.app.claim.ClaimAmount;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateTemplate {
    static final int NAME_MAX = 200;
    static final int NOTE_MAX = 2000;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid TemplateRequest request, Out<ValidTemplate> body)
            throws InvalidSettingException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSettingException("Give the template a name.");
        }
        if (name.length() > NAME_MAX) {
            throw new InvalidSettingException("The template's name is too long.");
        }
        BigDecimal amount;
        try {
            // a template's amount follows the claim form's rule; a negative one (a correction) needs a claim to correct
            amount = ClaimAmount.parse(request.amount());
        } catch (InvalidClaimException e) {
            throw new InvalidSettingException(e.getMessage());
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.length() > NOTE_MAX) {
            throw new InvalidSettingException("The note is too long.");
        }
        body.set(new ValidTemplate(request.user().trim(), name, amount, note));
    }
}
