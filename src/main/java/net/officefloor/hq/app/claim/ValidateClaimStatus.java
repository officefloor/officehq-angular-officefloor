package net.officefloor.hq.app.claim;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimStatus {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid ClaimStatusRequest request, Out<ClaimStatusChange> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String action = request.action() == null ? "" : request.action().trim();
        String user = request.user().trim();
        body.set(switch (action) {
        case "open" -> new ClaimStatusChange(user, "OPEN", List.of("DRAFT"), "CLAIM_OPENED");
        case "settle" -> {
            String batch = request.batch() == null || request.batch().trim().isEmpty() ? null : request.batch().trim();
            if (batch != null && batch.length() > 64) {
                throw new InvalidClaimException("A bulk settle key is at most 64 characters.");
            }
            String onText = request.on() == null ? "" : request.on().trim();
            java.time.LocalDate on = null;
            if (!onText.isEmpty()) {
                try {
                    on = java.time.LocalDate.parse(onText);
                } catch (java.time.format.DateTimeParseException notADate) {
                    throw new InvalidClaimException("The settle date must be a date (yyyy-mm-dd).");
                }
            }
            yield new ClaimStatusChange(user, "SETTLED", List.of("OPEN"), "CLAIM_SETTLED", null, batch, on);
        }
        case "void" -> {
            // the reason chosen from the sheet's void reasons (null: none chosen); checked against the list on apply
            String reason = request.reason() == null || request.reason().trim().isEmpty() ? null : request.reason().trim();
            yield new ClaimStatusChange(user, "VOID", List.of("DRAFT", "OPEN", "PENDING", "SETTLED", "REVIEW"), "CLAIM_VOIDED", reason);
        }
        case "review" -> new ClaimStatusChange(user, "OPEN", List.of("REVIEW"), "CLAIM_REVIEWED");
        case "approve" -> new ClaimStatusChange(user, "SETTLED", List.of("PENDING"), "CLAIM_APPROVED");
        case "reject" -> {
            String reason = request.reason() == null ? "" : request.reason().trim();
            if (reason.isEmpty()) {
                throw new InvalidClaimException("Give a reason for rejecting the claim.");
            }
            yield new ClaimStatusChange(user, "OPEN", List.of("PENDING"), "CLAIM_REJECTED", reason);
        }
        case "delete" -> new ClaimStatusChange(user, "DELETED", List.of("DRAFT"), "CLAIM_DELETED");
        case "restore" -> new ClaimStatusChange(user, "DRAFT", List.of("DELETED"), "CLAIM_RESTORED");
        default -> throw new InvalidClaimException("Unknown claim action: " + action + ".");
        });
    }
}
