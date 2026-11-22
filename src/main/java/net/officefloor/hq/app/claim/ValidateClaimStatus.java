package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import net.officefloor.hq.app.history.AsOfSheets;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a change of a claim's status on a sheet that exists; a settle as of a date works out the claim's due then. */
public class ValidateClaimStatus {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, SettingsRepository settings, SheetRepository sheets, ClaimRepository claims,
            PersonRepository people, RateRepository rates, AsOfSheets asOf, Out<ClaimStatusChange> out)
            throws InvalidClaimException, ClaimNotFoundException {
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
        ClaimStatus.Action action;
        try {
            action = ClaimStatus.Action.valueOf(
                    (request.action() == null ? "" : request.action().trim()).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidClaimException("The action must be open, settle, void, approve, reject, delete, restore or review");
        }
        String reason = null;
        if (action == ClaimStatus.Action.REJECT) {
            reason = request.reason() == null ? "" : request.reason().trim();
            if (reason.isEmpty()) {
                throw new InvalidClaimException("Give a reason to reject the claim");
            }
            if (reason.length() > 1000) {
                throw new InvalidClaimException("A reason is at most 1000 characters");
            }
        }
        if (action == ClaimStatus.Action.VOID) {
            // A void's reason is checked against the sheet's list when the claim is voided; blank is none.
            String chosen = request.reason() == null ? "" : request.reason().trim();
            reason = chosen.isEmpty() ? null : chosen;
        }
        LocalDate on = null;
        BigDecimal dueOn = null;
        if (action == ClaimStatus.Action.SETTLE && request.on() != null && !request.on().isBlank()) {
            // Settled as of a date: the claim's due as it stood at the end of that day is frozen (worked out here,
            // before the change's transaction, from the sheet as it stood then).
            try {
                on = LocalDate.parse(request.on().trim());
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The settle date must be a date (yyyy-mm-dd)");
            }
            LocalDate today = sheets.find(id).orElseThrow().today();
            if (on.isAfter(today)) {
                throw new InvalidClaimException("A claim cannot be settled as of " + on + ", after the sheet's today " + today);
            }
            long cid;
            try {
                cid = Long.parseLong(claimId.trim());
            } catch (NumberFormatException e) {
                throw new ClaimNotFoundException(claimId);
            }
            if (claims.find(id, cid).isEmpty()) {
                throw new ClaimNotFoundException(claimId);
            }
            ClaimDueAsOf.Due then = ClaimDueAsOf.of(id, cid, on, asOf, claims, people, rates, settings, sheets).orElse(null);
            if (then == null) {
                throw new InvalidClaimException("The claim did not exist on " + on);
            }
            dueOn = then.due();
        }
        out.set(new ClaimStatusChange(id, request.user().trim(), action, reason, on, dueOn));
    }
}
