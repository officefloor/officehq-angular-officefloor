package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the status action and check it names a known change before anything is loaded. */
public class ValidateClaimAction {

    public void validate(@RequestBody ClaimStatusRequest request, Out<ClaimAction> actionOut,
            Out<ClaimReason> reasonOut, Out<SettleAsOf> asOfOut)
            throws InvalidClaimException {
        String action = request == null || request.action() == null ? "" : request.action().trim();
        ClaimAction chosen;
        try {
            chosen = ClaimAction.valueOf(action.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("Choose open, settle, approve, reject, void, delete, restore or review.");
        }
        String reason = request.reason() == null ? "" : request.reason().trim().replaceAll("\\s+", " ");
        if (chosen == ClaimAction.REJECT && reason.isEmpty()) {
            throw new InvalidClaimException("Give the reason the claim is rejected.");
        }
        String date = request.date() == null ? "" : request.date().trim();
        java.time.LocalDate asOf = null;
        if (chosen == ClaimAction.SETTLE && !date.isEmpty()) {
            try {
                asOf = java.time.LocalDate.parse(date, java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd")
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidClaimException("The settle date must be a real date (yyyy-mm-dd).");
            }
        }
        asOfOut.set(new SettleAsOf(asOf));
        actionOut.set(chosen);
        reasonOut.set(new ClaimReason(chosen == ClaimAction.REJECT || chosen == ClaimAction.VOID ? reason : ""));
    }
}
