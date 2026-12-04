package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/proof: raise a claim's proofs count by one, audit it
 * (CLAIM_PROOF_ADDED ending proofs=, then kind= when a kind was chosen; receipt when none is)  and answer with it. Refused, writing nothing, for a SETTLED or VOID
 * claim, or a claim dated in a closed period. Proofs move no figure, so no roll-up lines follow.
 */
public class AddClaimProof {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, PeriodStore periods,
            @RequestParam(name = "kind", required = false) String kind,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String chosen = kind == null || kind.trim().isEmpty() ? null : kind.trim();
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
        }
        Claim after = store.addProof(sheet, id,
                chosen == null ? net.officefloor.hq.app.settings.SettingsStore.RECEIPT : chosen).after();
        audit.record("CLAIM_PROOF_ADDED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " proofs=" + after.proofs()
                + (chosen != null ? " kind=" + chosen : ""));
        response.send(after);
    }
}
