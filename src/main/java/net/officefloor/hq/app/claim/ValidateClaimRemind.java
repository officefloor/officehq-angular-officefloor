package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimRemind {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimRemindRequest request, Out<ClaimRemind> body) throws ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(new ClaimRemind(request.user().trim()));
    }
}
