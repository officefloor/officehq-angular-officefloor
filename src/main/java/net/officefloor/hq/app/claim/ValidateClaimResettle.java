package net.officefloor.hq.app.claim;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimResettle {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid ClaimResettleRequest request, Out<ClaimResettle> body) throws ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(new ClaimResettle(request.user().trim()));
    }
}
