package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Re-dates an OPEN or PENDING claim of the sheet (a steward only), writes CLAIM_REDATED (naming the claim with its new
 * date and number, ending {@code old=<old date> new=<new date>}) and the moved figures, and publishes the sheet. The
 * due-by stays as it was fixed and a figure bound by a statement stays bound; the claim's period is the one containing
 * its due-by, so it (and the claim's number) stays as it was. Refused for a date after its person's retirement or a
 * claim whose due-by lies in a closed period.
 */
public class ApplyRedate {

    private static final Set<ClaimStatus> REDATABLE = Set.of(ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidRedate redate, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        sheet.set(redate(id, Ids.parse(claimId), redate.date(), user, audit, repository));
    }

    /** Re-date one claim of the sheet by the rules above, writing its audit records; the sheet after it. */
    static Sheet redate(String id, long cid, java.time.LocalDate date, String user, SheetAudit audit,
            SheetRepository repository) throws ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        Long personId = cid < 0 ? null : repository.claimPersonId(id, cid);
        if (personId == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidClaimStatusException("Only a steward may re-date a claim", true);
        }
        StoredClaim claim = repository.claim(id, cid);
        if (!REDATABLE.contains(claim.status())) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be re-dated", true);
        }
        repository.checkOpenPeriod(id, claim.dueBy());
        try {
            repository.checkNotRetired(id, personId, date);
        } catch (InvalidClaimException e) {
            throw new InvalidClaimStatusException(e.getMessage(), true);
        }
        Sheet before = repository.find(id);
        if (!repository.redateClaim(id, cid, date, REDATABLE)) {
            throw new InvalidClaimStatusException("The claim could not be re-dated", true);
        }
        String number = claim.number();
        audit.claimEvent(id, user, "CLAIM_REDATED", claim.person(), claim.amount(), date, number,
                " old=" + claim.date() + " new=" + date);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }
}
