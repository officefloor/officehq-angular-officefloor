package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimComment {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimCommentRequest request, Out<ClaimComment> body)
            throws ViewerRefusedException, InvalidClaimException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("A comment must not be empty.");
        }
        body.set(new ClaimComment(request.user().trim(), text));
    }
}
