package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds a line to a DRAFT claim: its amount becomes its lines' quantities times unit amounts added up, and
 * CLAIM_LINE_ADDED is written. Adding a line counts as editing the claim.
 */
public class ApplyClaimLine {
    private static final String NOT_DRAFT = "Only a DRAFT claim can have lines added.";

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimLine line, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, Rollup rollup, Audit audit, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"DRAFT".equals(current.status())) {
            throw new InvalidClaimException(NOT_DRAFT);
        }
        if (current.lockedBy() != null && !current.lockedBy().equals(line.user())) {
            throw new InvalidClaimException("The claim is being edited by " + current.lockedBy() + ".");
        }
        ClosedPeriods.refuse(periods, id, current);
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.addLine(id, cid, line.label(), line.qty(), line.unit())) {
            throw new InvalidClaimException(NOT_DRAFT);
        }
        // the last editor, like the opener, may not settle or approve the claim
        claims.setEditedBy(id, cid, line.user());
        ClaimResponse changed = claims.find(id, cid).orElse(current);
        String name = people.name(id, changed.personId()).orElse("");
        audit.change("CLAIM_LINE_ADDED", id, line.user(), "person=" + name, "amount=" + changed.amount(),
                "date=" + changed.date(), "label=" + line.label(), "qty=" + line.qty(),
                "unit=" + line.unit().setScale(2).toPlainString());
        rollup.record(id, line.user(), before);
        claim.set(changed);
    }
}
