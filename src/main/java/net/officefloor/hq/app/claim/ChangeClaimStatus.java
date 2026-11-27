package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Move a claim along its status: open (DRAFT to OPEN), settle (OPEN to SETTLED) or void (DRAFT or
 * OPEN to VOID). A change that is not allowed is refused and writes nothing.
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimRepository claims, Audit audit,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String action = request == null || request.action() == null ? "" : request.action().trim();
        List<String> from;
        String to;
        String event;
        switch (action) {
            case "open" -> {
                from = List.of("DRAFT");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "settle" -> {
                from = List.of("OPEN");
                to = "SETTLED";
                event = "CLAIM_SETTLED";
            }
            case "void" -> {
                from = List.of("DRAFT", "OPEN");
                to = "VOID";
                event = "CLAIM_VOIDED";
            }
            default -> throw new InvalidSheetException("Unknown status change.");
        }
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!from.contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be " + switch (action) {
                case "open" -> "opened";
                case "settle" -> "settled";
                default -> "voided";
            } + ".");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        if (!claims.changeStatus(id, cid, from, to))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // Numbered only once the status change went through, so a refused open uses no number.
        Long number = claim.number();
        Long auditNumber = number;
        if (action.equals("open")) {
            number = claims.nextNumber(id);
            auditNumber = number;
            claims.setNumber(id, cid, number);
        } else if (action.equals("void") && number != null) {
            number = null;
            claims.setNumber(id, cid, null);
        }
        audit.record(event + " sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (auditNumber == null ? "" : " number=" + auditNumber));
        response.send(new ClaimResponse(cid, claim.personId(), claim.amount(), claim.date(), claim.note(), to, number));
    }
}
