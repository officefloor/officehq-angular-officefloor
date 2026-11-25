package net.officefloor.hq.app.claim;

import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/shares: share a claim with another person on the sheet
 * at a percent (two decimals, more than 0.00). Each holder's part is worked out from their own grade's
 * rate (see the rollup). The claim's own person, a person already holding a
 * share of it, shares totalling more than 100.00, a SETTLED, VOID or DELETED claim, a claim (other
 * than a DRAFT) in a closed period, a viewer and an archived sheet are refused and write nothing. Writes CLAIM_SHARED
 * (the claim's fields, then with=<holder> share=<share>) and the figures that moved.
 */
public class ShareClaim {

    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    public void share(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimShareRequest request, ClaimStore store, PersonStore people, SettingsStore settings,
            PeriodStore periods, Audit audit, Rollup rollup, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        String status = claim.status();
        if ("SETTLED".equals(status) || "VOID".equals(status) || "DELETED".equals(status))
            throw new InvalidClaimException("A settled, void or deleted claim cannot be shared.");
        String raw = request.personId() == null ? "" : request.personId().trim();
        if (raw.isEmpty()) throw new InvalidClaimException("Choose the person to share the claim with.");
        long holderId;
        try {
            holderId = Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose the person to share the claim with.");
        }
        Person holder = people.find(sheet, holderId);
        if (holder == null) throw new InvalidClaimException("No such person on this sheet.");
        if (holderId == claim.personId())
            throw new InvalidClaimException("A claim cannot be shared with its own person.");
        for (ClaimShare s : claim.shares())
            if (s.personId() == holderId)
                throw new InvalidClaimException(holder.name() + " already holds a share of this claim.");
        String pct = request.share() == null ? "" : request.share().trim();
        if (!SHARE.matcher(pct).matches())
            throw new InvalidClaimException("Enter a share as a percent with up to two decimals.");
        long bp = new ClaimShare(holderId, holder.name(), pct).bp();
        if (bp <= 0) throw new InvalidClaimException("Enter a share of more than 0.00.");
        long total = bp;
        for (ClaimShare s : claim.shares()) total += s.bp();
        if (total > 10000) throw new InvalidClaimException("The shares would total more than 100.00.");
        // a DRAFT claim counts in no total, so sharing it moves no closed period's fixed figures
        if (!"DRAFT".equals(status)) ClaimGuard.notClosed(periods, sheet, claim);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        store.share(sheet, id, holderId, bp);
        String[] base = claim.auditFields(store.personName(sheet, claim.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "with=" + holder.name();
        fields[base.length + 1] = "share=" + Claim.money(bp);
        audit.change("CLAIM_SHARED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(store.find(sheet, id));
    }
}
