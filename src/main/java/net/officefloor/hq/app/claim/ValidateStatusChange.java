package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a status change before anything is written: a loaded sheet, a signed-in user, a known action. */
public class ValidateStatusChange {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody StatusChangeRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            ClaimRepository repository, net.officefloor.hq.app.voidreason.VoidReasonRepository voidReasons,
            Out<ValidStatusChange> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String action = request == null || request.action() == null ? "" : request.action().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        ClaimStatus.Action parsed;
        try {
            parsed = ClaimStatus.Action.valueOf(action.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("Choose open, settle, void, approve, reject, resettle, delete, restore or review.");
        }
        String reason = null;
        if (parsed == ClaimStatus.Action.REJECT) {
            // The reason goes into one audit field, so it is kept to one line with single spaces.
            reason = request.reason() == null ? "" : request.reason().trim().replaceAll("\\s+", " ");
            if (reason.isEmpty()) {
                throw new InvalidClaimException("Give a reason for rejecting the claim.");
            }
            if (reason.length() > 200) {
                throw new InvalidClaimException("Keep the reason to 200 characters.");
            }
        }
        if (parsed == ClaimStatus.Action.VOID) {
            // While the sheet has void reasons, a void needs one chosen from the list.
            java.util.List<String> reasons = voidReasons.reasons(id);
            if (!reasons.isEmpty()) {
                String given = request.reason() == null ? "" : request.reason().trim().replaceAll("\\s+", " ");
                if (given.isEmpty()) {
                    throw new InvalidClaimException("Choose a reason for voiding the claim.");
                }
                reason = reasons.stream().filter(given::equals).findFirst()
                        .orElseThrow(() -> new InvalidClaimException("Choose a void reason from the sheet's list."));
            }
        }
        java.time.LocalDate on = null;
        String onText = request.on() == null ? "" : request.on().trim();
        if (parsed == ClaimStatus.Action.SETTLE && !onText.isEmpty()) {
            try {
                on = java.time.LocalDate.parse(onText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidClaimException("Give the settle date as yyyy-mm-dd.");
            }
            java.time.LocalDate today = repository.today(id);
            if (on.isAfter(today)) {
                throw new InvalidClaimException("A claim cannot be settled as of a date after the sheet's today (" + today + ").");
            }
        }
        body.set(new ValidStatusChange(id, by, parsed, reason, on));
    }
}
