package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Waive an OPEN or PENDING claim's late charge (a steward only): from then on the claim bears no late charge,
 * whatever its overdue state. Anyone else, a claim in any other status, or a claim already waived is refused and
 * nothing is written. CLAIM_WAIVED is written, then the rollup of any figures that moved.
 */
public class ApplyClaimWaive {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimWaive change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            SettingsRepository settings, Audit audit, Rollup rollup, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()))) {
            throw new InvalidClaimException("Only a steward can waive a claim's late charge.");
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"OPEN".equals(current.status()) && !"PENDING".equals(current.status())) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim's late charge can be waived; this one is "
                    + current.status() + ".");
        }
        if (current.waived()) {
            throw new InvalidClaimException("The claim's late charge is already waived.");
        }
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.waive(id, cid)) {
            throw new InvalidClaimException("The claim's late charge cannot be waived.");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        audit.change("CLAIM_WAIVED", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
