package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to VOID, refusing it when the user's role may not void (the permission matrix) or its status
 * does not allow; the claim keeps the number it had (a number is never reused) and goes on to the next step.
 * A SETTLED claim may be voided only by a steward, and only within {@value #SETTLED_VOID_DAYS} days of its
 * settlement (the status log's last SETTLED date) by the sheet's today; it keeps its frozen figure, which leaves
 * every total.
 */
public class VoidClaim {
    static final int SETTLED_VOID_DAYS = 7;

    public VoidedClaim apply(@Val Claim claim, ClaimRepository repository, SettingsRepository settings,
            SheetRepository sheets, ClaimLog log, HttpServletRequest request) throws InvalidClaimStatusException {
        String user = AuditLine.user(request);
        if (!settings.allowed(claim.sheetId(), user, "void")) {
            throw new InvalidClaimStatusException("Your role may not void a claim.");
        }
        if (claim.status() != ClaimStatus.SETTLED) {
            return new VoidedClaim(ClaimStatusChange.to(claim, ClaimStatus.VOID, repository), false);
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
        return new VoidedClaim(claim.withStatus(ClaimStatus.VOID), true);
    }
}
