package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Opens each selected claim that can be opened, in list order: people in the order they were added
 * (by id), newest claim first within a person. A claim that cannot be opened (not on the sheet, not a
 * draft, dated in a closed period, of a flagged person
 * opened by anyone but a steward, or
 * over its period's cap on open claims per person, or its person at the sheet's maximum of open claims) is left as it is and counted as refused. Each opening (unnumbered until
 * the claim is settled) is recorded as a single opening would be: its CLAIM_OPENED line, then the
 * figures it moved.
 */
public class BulkOpenClaims {
    public void open(@Val ValidBulkOpen request, ClaimRepository repository, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, Out<BulkOpened> result) {
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : request.claimIds()) {
            var claim = repository.find(request.sheetId(), id);
            if (claim.isPresent()) found.add(claim.get());
            else refused++;
        }
        repository.sortInListOrder(request.sheetId(), found);
        List<ClaimResponse> opened = new ArrayList<>();
        // A role the permission matrix does not let open has every selected claim refused.
        boolean allowed = settings.allows(request.sheetId(), request.user(), "open")
                && !settings.isReadOnly(request.sheetId(), request.user());
        for (Claim claim : found) {
            // A claim whose due is above the review threshold goes to REVIEW, and counts as opened.
            boolean review = allowed && ApplyStatusChange.goesToReview(claim, repository, settings);
            ClaimStatus to = review ? ClaimStatus.REVIEW : ClaimStatus.OPEN;
            if (!allowed || !ClaimStatus.Action.OPEN.allowedFrom(claim.status())
                    || periods.closedOn(request.sheetId(), claim.dueBy()).isPresent()
                    || !NoteRule.allowsOpen(claim, repository, settings)
                    || !repository.flagAllowsOpen(claim, request.user())
                    || repository.capReached(claim) != null
                    || ApplyStatusChange.maxOpenReached(claim, repository, settings) != null
                    || !repository.updateStatus(claim.withStatus(to, claim.number()), claim.status())) {
                refused++;
                continue;
            }
            // Unnumbered until it is settled.
            Claim changed = claim.withStatus(review ? ClaimStatus.REVIEW : ClaimStatus.OPEN, claim.number())
                    .withOpenedBy(request.user());
            repository.updateNumber(changed);
            repository.log(changed, request.user());
            ClaimResponse response = ClaimResponse.from(changed, repository);
            audit.record(ClaimAudit.line(review ? "CLAIM_REVIEW" : ClaimStatus.Action.OPEN.event, request.sheetId(),
                    request.user(), response, changed.number(), repository));
            rollup.record(request.sheetId(), request.user());
            opened.add(response);
        }
        result.set(new BulkOpened(opened.size(), refused, opened));
    }
}
