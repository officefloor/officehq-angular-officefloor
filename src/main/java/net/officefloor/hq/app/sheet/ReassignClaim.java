package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Move a DRAFT, OPEN or PENDING claim to another person on the sheet; only a role the
 * permission matrix allows to reassign (by default a steward) may. The claim keeps its
 * date, takes the next number of its sequence when it has one (a draft has none), loses any figure a statement bound it to (it is live until its new person's next
 * statement) and lists first under its new person. A SETTLED or VOID claim, a correction (it names a settled
 * claim of its own person), a claim whose due-by is in a closed period or after the new person's retirement is refused
 * and nothing changes. Writes CLAIM_REASSIGNED, then the ROLLUP and TOTALS lines of the figures it moved.
 */
public class ReassignClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ReassignRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        if (request == null || request.personId() == null) {
            throw new InvalidSheetException("Choose the person to move the claim to.");
        }
        long to = request.personId();
        store.ensure(id);
        Rollup figures = Rollup.of(id, store);
        move(id, cid, to, user, store, audit, false);
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }

    /**
     * Move one claim to a person by the rules of a single move, writing its CLAIM_REASSIGNED line (not the
     * rollup lines). A bulk move takes a claim already that person's as a move ({@code sameAllowed}).
     */
    static void move(String id, long cid, long to, String user, SheetStore store, Audit audit,
            boolean sameAllowed) throws InvalidSheetException {
        String by = user == null ? null : user.trim();
        Permissions.check(id, "reassign", by, store, "Your role may not move a claim to another person.");
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be moved to another person.");
        }
        Long from = store.claimPersonId(id, cid);
        if (!store.hasPerson(id, to)) {
            throw new InvalidSheetException("No such person on this sheet.");
        }
        if (!sameAllowed && from != null && from == to) {
            throw new InvalidSheetException("The claim is already that person's.");
        }
        if (store.claimCorrects(id, cid) != null) {
            throw new InvalidSheetException("A correction cannot be moved to another person.");
        }
        LocalDate date = store.claimDate(id, cid);
        store.checkOpenPeriodOfClaim(id, cid);
        store.checkNotRetired(id, to, date);
        String fromName = store.claimPersonName(id, cid);
        if (!store.reassignClaim(id, cid, status, to)) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_REASSIGNED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " from=" + fromName + " to=" + facts.person());
    }
}
