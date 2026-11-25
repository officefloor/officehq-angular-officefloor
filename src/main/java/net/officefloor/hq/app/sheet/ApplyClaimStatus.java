package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Moves a claim of the sheet to the validated status when its current status allows it, and publishes the sheet. */
public class ApplyClaimStatus {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimStatus status, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        String id = SheetIds.valid(sheetId);
        sheet.set(change(id, Ids.parse(claimId), status, user, audit, repository));
    }

    /** Moves one claim of the sheet to the status, writing its audit records; returns the sheet after the change.
     *  A refused change throws and writes nothing. */
    static Sheet change(String id, long cid, ClaimStatus status, String user, SheetAudit audit,
            SheetRepository repository) throws ClaimNotFoundException, InvalidClaimStatusException,
            ClosedPeriodException {
        Sheet before = repository.find(id);
        ClaimStatus current = cid < 0 ? null : repository.claimStatus(id, cid);
        if (current == null) {
            throw new ClaimNotFoundException("No such claim on this sheet");
        }
        repository.checkOpenPeriod(id, repository.claim(id, cid).date());
        String by = user == null ? "" : user.trim();
        if (status == ClaimStatus.SETTLED && current == ClaimStatus.OPEN) {
            String openedBy = repository.claim(id, cid).openedBy();
            if (openedBy != null && openedBy.equals(by)) {
                throw new InvalidClaimStatusException("The user who opened a claim cannot settle it", true);
            }
            BigDecimal limit = repository.clerkLimit(id);
            if (limit != null && !"steward".equals(repository.role(id, by))) {
                String due = settleDue(repository, id, cid);
                if (!SheetRepository.NA.equals(due) && new BigDecimal(due).compareTo(limit) > 0) {
                    throw new InvalidClaimStatusException("A clerk can only settle a claim whose due is at or below "
                            + limit.toPlainString(), true);
                }
            }
        }
        String settling = status == ClaimStatus.SETTLED ? settleDue(repository, id, cid) : null;
        if (!repository.moveClaim(id, cid, status)) {
            throw new InvalidClaimStatusException(refusal(current, status), true);
        }
        StoredClaim claim = repository.claim(id, cid);
        Integer number = claim.number();
        String due = null;
        if (status == ClaimStatus.SETTLED) {
            due = settling;
            repository.setSettledDue(id, cid, SheetRepository.NA.equals(due) ? null : new BigDecimal(due));
        }
        if (status == ClaimStatus.OPEN) {
            number = repository.numberClaim(id, cid);
            repository.setOpenedBy(id, cid, by);
        } // a voided claim keeps its number; the number is never given again
        audit.claimStatus(id, user, status, claim.person(), claim.amount(), claim.date(), number, due);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        return after;
    }

    /** The due a claim of the sheet settles at: the due it shows now — its figure (bound by a statement, else
     *  live) plus any late charge — or n/a. Read before the claim moves, while it is still OPEN. */
    private static String settleDue(SheetRepository repository, String id, long cid) {
        String due = repository.currentDue(id, cid);
        if (due != null && !SheetRepository.NA.equals(due)) {
            return due;
        }
        // shown n/a (bound to n/a or no rate): settles at its live due, as before
        return SheetRepository.due(repository.claim(id, cid).amount(), repository.claimRate(id, cid),
                repository.floor(id), repository.claimRounding(id, cid));
    }

    private static String refusal(ClaimStatus current, ClaimStatus target) {
        String verb = switch (target) {
            case OPEN -> "opened";
            case SETTLED -> "settled";
            default -> "voided";
        };
        return "A " + current + " claim cannot be " + verb;
    }
}
