package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a status change: OPEN, SETTLED, VOID, APPROVE, or REJECT with a reason. */
public class ValidateClaimStatus {
    public void validate(@RequestBody ClaimStatusRequest request, Out<ClaimAction> action)
            throws InvalidClaimStatusException {
        String s = request == null || request.status() == null ? "" : request.status().trim();
        ClaimAction.Kind kind = switch (s) {
            case "OPEN" -> ClaimAction.Kind.OPEN;
            case "SETTLED" -> ClaimAction.Kind.SETTLE;
            case "VOID" -> ClaimAction.Kind.VOID;
            case "APPROVE" -> ClaimAction.Kind.APPROVE;
            case "REJECT" -> ClaimAction.Kind.REJECT;
            case "RESETTLE" -> ClaimAction.Kind.RESETTLE;
            case "DELETE" -> ClaimAction.Kind.DELETE;
            case "RESTORE" -> ClaimAction.Kind.RESTORE;
            case "REVIEW" -> ClaimAction.Kind.REVIEW;
            default -> null;
        };
        if (kind == null) {
            throw new InvalidClaimStatusException("A claim can only be opened, settled, voided, approved, rejected, re-settled, deleted, restored or reviewed",
                    false);
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (kind == ClaimAction.Kind.REJECT && reason.isEmpty()) {
            throw new InvalidClaimStatusException("A reject needs a reason", false);
        }
        if (reason.length() > 200) {
            throw new InvalidClaimStatusException("A reason is at most 200 characters", false);
        }
        String onText = request.on() == null ? "" : request.on().trim();
        java.time.LocalDate on = null;
        if (kind == ClaimAction.Kind.SETTLE && !onText.isEmpty()) {
            try {
                on = java.time.LocalDate.parse(onText);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidClaimStatusException("The settle date must be a date (yyyy-MM-dd)", false);
            }
        }
        action.set(new ClaimAction(kind,
                (kind == ClaimAction.Kind.REJECT || kind == ClaimAction.Kind.VOID) && !reason.isEmpty() ? reason : null,
                on, null));
    }
}
