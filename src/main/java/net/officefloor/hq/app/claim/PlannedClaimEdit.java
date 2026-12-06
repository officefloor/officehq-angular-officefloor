package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;

/**
 * Changes the amount of a claim a plan made exactly as the claim form edits it (its date, note, reference and tags
 * kept): left as it is (false) when it is not a DRAFT, already has that amount, has lines, is locked to another user,
 * has its due-by in a closed period or is dated after its person's retirement; otherwise stored with the user as its
 * last editor and audited (CLAIM_EDITED).
 */
public final class PlannedClaimEdit {
    private PlannedClaimEdit() {
    }

    public static boolean changeAmount(Claim claim, long amountCents, String user, ClaimRepository repository,
            ClaimLines lines, ClaimLocks locks, PeriodRepository periods, PersonRepository people, Audit audit) {
        if (claim == null || claim.status() != ClaimStatus.DRAFT || claim.amountCents() == amountCents) {
            return false;
        }
        if (lines.has(claim.id())) {
            return false;
        }
        String holder = locks.lockedBy(claim.sheetId(), claim.id());
        if (holder != null && !holder.equals(user)) {
            return false;
        }
        try {
            ClosedPeriodGuard.check(claim.sheetId(), claim.dueBy(), periods);
            RetirementGuard.check(people.find(claim.sheetId(), claim.personId()), claim.date());
        } catch (ClaimInClosedPeriodException | ClaimAfterRetirementException e) {
            return false;
        }
        Claim updated = new Claim(claim.id(), claim.sheetId(), claim.personId(), amountCents, claim.date(),
                claim.note(), claim.status(), claim.number(), claim.settledDueCents(), claim.openedBy(),
                claim.stated(), claim.statedDueCents(), claim.corrects(), claim.dueBy(), claim.deferredUntil(),
                claim.proofs(), claim.splitFrom(), claim.lateEntry(), claim.remindedOn(), claim.ref(), claim.tags(),
                claim.mark());
        repository.update(updated);
        repository.setEditedBy(claim.id(), user);
        ClaimAudit.record(audit, "CLAIM_EDITED", updated, user, people);
        return true;
    }
}
