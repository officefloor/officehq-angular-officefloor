package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** A blank alias is refused; the alias is passed on trimmed. */
public class ValidateAlias {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid AliasRequest request, Out<AliasRequest> body)
            throws InvalidPersonException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        if (request.alias() == null || request.alias().trim().isEmpty()) {
            throw new InvalidPersonException("Type an alias.");
        }
        body.set(new AliasRequest(request.user().trim(), request.alias().trim()));
    }
}
