package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
 * Defers an OPEN claim until a date after the sheet's today and writes CLAIM_DEFERRED. A claim that is
 * not OPEN, a date not after today, or a claim in a closed period is refused and nothing is written.
 */
public class ApplyClaimDefer {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimDefer change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, LocalDate.parse(current.date()));
        if (!change.until().isAfter(today)) {
            throw new InvalidClaimException("A claim can only be deferred to a date after " + today + ".");
        }
        Rollup.Snapshot before = rollup.take(id);
        // locks the claim row, and only while it is still OPEN
        if (!claims.defer(id, cid, change.until())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("Only an OPEN claim can be deferred; this one is " + now + ".");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        fields.add("until=" + change.until());
        audit.change("CLAIM_DEFERRED", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
