package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.voidreason.VoidReasonRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to VOID, refusing it when the user's role may not void (the permission matrix) or its status
 * does not allow; the claim keeps the number it had (a number is never reused) and goes on to the next step.
 * A SETTLED claim may be voided only by a steward, and only within {@value #SETTLED_VOID_DAYS} days of its
 * settlement (the status log's last SETTLED date) by the sheet's today; it keeps its frozen figure, which leaves
 * every total. While the sheet's list of void reasons is not empty, the void needs a reason from it (kept on the
 * claim); a reason given while the list is empty is ignored.
 */
public class VoidClaim {
    static final int SETTLED_VOID_DAYS = 7;

    public VoidedClaim apply(@Val Claim claim, @Val VoidRequest body, VoidReasonRepository reasons,
            ClaimRepository repository, SettingsRepository settings,
            SheetRepository sheets, ClaimLog log, HttpServletRequest request) throws InvalidClaimStatusException {
        String user = AuditLine.user(request);
        if (!settings.allowed(claim.sheetId(), user, "void")) {
            throw new InvalidClaimStatusException("Your role may not void a claim.");
        }
        String reason = reason(claim.sheetId(), body, reasons);
        VoidedClaim voided = change(claim, repository, settings, sheets, log, user);
        if (reason != null) repository.setVoidReason(claim.id(), reason);
        return new VoidedClaim(voided.claim(), voided.wasSettled(), reason);
    }

    /** The reason from the sheet's list the void needs; null when the list is empty. */
    private static String reason(String sheetId, VoidRequest body, VoidReasonRepository reasons)
            throws InvalidClaimStatusException {
        List<String> list = reasons.list(sheetId);
        if (list.isEmpty()) return null;
        String reason = body == null ? null : body.reason();
        if (reason == null) {
            throw new InvalidClaimStatusException("Choose a void reason from the sheet's list.");
        }
        if (!list.contains(reason)) {
            throw new InvalidClaimStatusException("\"" + reason + "\" is not a void reason on the sheet's list.");
        }
        return reason;
    }

    private static VoidedClaim change(Claim claim, ClaimRepository repository, SettingsRepository settings,
            SheetRepository sheets, ClaimLog log, String user) throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.SETTLED) {
            return new VoidedClaim(ClaimStatusChange.to(claim, ClaimStatus.VOID, repository), false, null);
        }
        if (!"steward".equals(settings.role(claim.sheetId(), user))) {
            throw new InvalidClaimStatusException("Only a steward can void a SETTLED claim.");
        }
        LocalDate settledOn = log.lastOn(claim.sheetId(), claim.id(), ClaimStatus.SETTLED);
        LocalDate today = sheets.today(claim.sheetId());
        if (settledOn == null || today.isAfter(settledOn.plusDays(SETTLED_VOID_DAYS))) {
            throw new InvalidClaimStatusException("A SETTLED claim can be voided only within " + SETTLED_VOID_DAYS
                    + " days of its settlement" + (settledOn == null ? "." : " on " + settledOn + "."));
        }
        if (!repository.changeStatus(claim.id(), ClaimStatus.SETTLED, ClaimStatus.VOID)) {
            throw new InvalidClaimStatusException("A SETTLED claim cannot become VOID.");
        }
        return new VoidedClaim(claim.withStatus(ClaimStatus.VOID), true, null);
    }
}
