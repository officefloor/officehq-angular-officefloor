package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a comment on a claim of a sheet that exists: refused for a viewer, an archived sheet or an empty text. */
public class ValidateClaimComment {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimCommentRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ClaimCommentChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String text = request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Type a comment first");
        }
        if (text.length() > 4000) {
            throw new InvalidClaimException("A comment is at most 4000 characters");
        }
        out.set(new ClaimCommentChange(id, request.user().trim(), text));
    }
}
