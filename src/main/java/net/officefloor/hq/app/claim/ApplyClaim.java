package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyClaim {
    private static final String NOT_DRAFT = "Only a DRAFT claim can be edited; void it and add a new one.";

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidClaim request, SheetRepository sheets, ClaimRepository claims, PersonRepository people, Audit audit,
            Rollup rollup, PeriodRepository periods, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        LocalDate date = request.date() == null ? today : request.date();
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"DRAFT".equals(current.status())) {
            throw new InvalidClaimException(NOT_DRAFT);
        }
        if (current.lockedBy() != null && !current.lockedBy().equals(request.user())) {
            throw new InvalidClaimException("The claim is being edited by " + current.lockedBy() + ".");
        }
        // an edit leaves the due-by as it was fixed, so the claim stays in the period it belongs to
        ClosedPeriods.refuse(periods, id, current);
        Retirement.refuse(people, id, current.personId(), date);
        Corrections.refuse(claims, id, current.personId(), request.corrects(), request.amount(), cid);
        ClaimRefs.refuseTakenRef(claims, id, request.ref(), cid);
        // a claim with lines takes its amount from them: an edit may not type another
        if (claims.hasLines(id, cid) && new java.math.BigDecimal(current.amount()).compareTo(request.amount()) != 0) {
            throw new InvalidClaimException("The claim has lines: its amount is their total, " + current.amount() + ".");
        }
        Rollup.Snapshot before = rollup.take(id);
        ClaimResponse edited = claims.update(id, cid, request.amount(), date, request.note(), request.corrects(),
                request.ref(), request.tagsGiven() ? request.tags() : current.tags())
                .orElseThrow(() -> new InvalidClaimException(NOT_DRAFT));
        // saving the editor releases its lock
        claims.unlock(id, cid, request.user());
        // the last editor, like the opener, may not settle or approve the claim
        claims.setEditedBy(id, cid, request.user());
        edited = claims.find(id, cid).orElse(edited);
        String name = people.name(id, edited.personId()).orElse("");
        // only a draft is edited, and a draft has no number
        audit.change("CLAIM_EDITED", id, request.user(), "person=" + name, "amount=" + edited.amount(),
                "date=" + edited.date());
        rollup.record(id, request.user(), before);
        claim.set(edited);
    }
}
