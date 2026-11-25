package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/proofs: raise a claim's proofs count by one. A SETTLED
 * or VOID claim, or one dated in a closed period, is refused. Writes CLAIM_PROOF_ADDED (the claim's
 * fields, then proofs=&lt;count&gt;, then kind=&lt;kind&gt; when a kind was chosen). A proof is a receipt
 * or a photo; one added with no kind chosen is a receipt.
 */
public class AddProof {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimProofRequest request, ClaimStore store, PeriodStore periods, Audit audit,
            SettingsStore roles, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        String kind = request.kind() == null ? "" : request.kind().trim();
        if (!kind.isEmpty() && !"receipt".equals(kind) && !"photo".equals(kind))
            throw new InvalidClaimException("A proof is a receipt or a photo.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if ("SETTLED".equals(claim.status()) || "VOID".equals(claim.status()))
            throw new InvalidClaimException("A settled or void claim cannot take a proof.");
        ClaimGuard.notClosed(periods, sheet, claim);
        if (!store.addProof(sheet, id, claim.status(), kind.isEmpty() ? "receipt" : kind))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = claim.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + (kind.isEmpty() ? 1 : 2));
        fields[base.length] = "proofs=" + saved.proofs();
        if (!kind.isEmpty()) fields[base.length + 1] = "kind=" + kind;
        audit.change("CLAIM_PROOF_ADDED", sheet, user, fields);
        response.send(saved);
    }
}
