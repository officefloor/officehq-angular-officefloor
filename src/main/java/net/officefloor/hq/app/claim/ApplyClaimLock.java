package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Open a claim's editor: lock the claim for everyone else until the editor is saved or cancelled, or the
 * sheet's today changes. Refused, taking no lock, for a viewer, an archived sheet, a claim that cannot be
 * edited (not a DRAFT, or dated in a closed period) and a claim another user's editor holds.
 */
public class ApplyClaimLock {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimLockChange change, SettingsRepository settings,
            ClaimRepository claims, PeriodRepository periods, Out<Claim> claimOut)
            throws ClaimNotFoundException, InvalidClaimException {
        if (settings.isViewer(change.sheetId(), change.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(change.sheetId())) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        long id = ApplyClaimUnlock.parse(claimId);
        Claim current = claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (current.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("A " + current.status() + " claim cannot be edited; void it and add a new one");
        }
        ClosedPeriods.refuse(periods, change.sheetId(), current.periodDate());
        if (!claims.lock(change.sheetId(), id, change.user())) {
            Claim now = claims.find(change.sheetId(), id).orElseThrow();
            throw new InvalidClaimException("The claim is being edited by " + now.lockedBy());
        }
        claimOut.set(claims.find(change.sheetId(), id).orElseThrow());
    }
}
