package net.officefloor.hq.app.claim;

import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Move each selected claim to one person, in list order (people in the order they were added, newest claim
 * first within a person), by the rules of moving one claim: the role must permit it, the claim must be DRAFT,
 * OPEN or PENDING, not in a closed period, and not dated after the person's retirement. Each moved claim
 * writes its CLAIM_REASSIGNED line and rollup lines; each that cannot be moved is refused and left as it is.
 */
public class ApplyBulkReassign {
    private static final Set<ClaimStatus> MOVABLE = Set.of(ClaimStatus.DRAFT, ClaimStatus.OPEN, ClaimStatus.PENDING);

    public void apply(@Val BulkReassignChange change, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup,
            Out<BulkReassignResponse> out) throws InvalidClaimException {
        String sheetId = change.sheetId();
        Person to = people.find(sheetId, change.personId())
                .orElseThrow(() -> new InvalidClaimException("Choose a person on this sheet to move the claims to"));
        BulkClaims.Selection selection = BulkClaims.inListOrder(sheetId, change.claimIds(), claims, people);
        boolean permitted = settings.permits(sheetId, "reassign", change.user());
        int reassigned = 0;
        int refused = selection.missing();
        for (Claim selected : selection.found()) {
            try {
                if (!permitted) {
                    throw new InvalidClaimException("Your role may not move a claim to another person on this sheet");
                }
                Rollup.Snapshot figures = rollup.snapshot(sheetId);
                Claim before = claims.find(sheetId, selected.id()).orElseThrow(() -> new InvalidClaimException("gone"));
                if (!MOVABLE.contains(before.status())) {
                    throw new InvalidClaimException("A " + before.status() + " claim cannot be moved");
                }
                Person from = people.find(sheetId, before.personId()).orElseThrow();
                ClosedPeriods.refuse(periods, sheetId, before.periodDate());
                Retirement.refuse(to, before.date());
                if (!claims.reassign(sheetId, before.id(), to.id())) {
                    throw new InvalidClaimException("The claim cannot be moved to another person");
                }
                if (before.number() != null) {
                    ClaimTransition.assignNumber(sheetId, before.id(), before.periodDate(), claims, periods, settings, sheets);
                }
                Claim claim = claims.find(sheetId, before.id()).orElseThrow();
                audit.record(ClaimAudit.line("CLAIM_REASSIGNED", change.user(), to, claim)
                        + " from=" + from.name() + " to=" + to.name());
                rollup.record(sheetId, change.user(), figures);
                reassigned++;
            } catch (InvalidClaimException e) {
                refused++;
            }
        }
        out.set(new BulkReassignResponse(reassigned, refused));
    }
}
