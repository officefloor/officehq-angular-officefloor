package net.officefloor.hq.app.claim;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Opening a claim's editor is a change like any other: a viewer (or an archived sheet) is refused. */
public class ValidateClaimLock {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimLockRequest request, Out<ClaimLock> body) throws ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(new ClaimLock(request.user().trim()));
    }
}
