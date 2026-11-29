package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Reminds an open or pending claim on the sheet's today; a claim in any other status, or one already
 * reminded on the sheet's today, is refused. A reminder at least the sheet's escalation gap after the
 * previous one escalates the claim, once ever.
 */
public class ApplyRemind {
    public void apply(@Val ValidRemind request, @Val Claim claim, ClaimRepository repository,
            net.officefloor.hq.app.setting.SettingRepository settings, Out<ClaimResponse> response,
            Out<RemindEscalation> escalation) throws InvalidClaimException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimException("Only an open or pending claim can be reminded. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        LocalDate last = repository.remindedOn(request.sheetId(), claim.id());
        if (request.today().equals(last)) {
            throw new InvalidClaimException("This claim was already reminded today (" + request.today() + ").");
        }
        if (!repository.remind(claim, request.today())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        escalation.set(new RemindEscalation(escalates(request, claim, last, repository, settings)));
        response.set(ClaimResponse.from(claim, repository));
    }

    /**
     * Whether the reminder escalates the claim: its previous reminder was at least the sheet's escalation
     * gap before the sheet's today, and it was never escalated before.
     */
    private static boolean escalates(ValidRemind request, Claim claim, LocalDate last, ClaimRepository repository,
            net.officefloor.hq.app.setting.SettingRepository settings) {
        String gap = settings.escalateAfter(request.sheetId());
        if (last == null || gap.isEmpty()) return false;
        long days = java.time.temporal.ChronoUnit.DAYS.between(last, request.today());
        return days >= Integer.parseInt(gap) && repository.escalate(claim);
    }
}
