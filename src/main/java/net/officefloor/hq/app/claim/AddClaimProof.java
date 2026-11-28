package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Raise a claim's proofs count by one. A SETTLED or VOID claim, or one dated in a closed period, is
 * refused, writing nothing.
 */
public class AddClaimProof {
    private static final List<String> ALLOWED = List.of("DRAFT", "OPEN", "PENDING");

    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimProofRequest request, ClaimRepository claims, PeriodRepository periods, Audit audit,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!ALLOWED.contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot take a proof.");
        periods.requireOpen(id, LocalDate.parse(claim.date()));
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        if (!claims.addProof(id, cid, ALLOWED))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        ClaimResponse changed = claims.find(id, cid);
        audit.record("CLAIM_PROOF_ADDED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " proofs=" + changed.proofs());
        response.send(changed);
    }
}
