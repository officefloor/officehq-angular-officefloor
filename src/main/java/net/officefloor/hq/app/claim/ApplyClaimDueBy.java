package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Set a DRAFT, OPEN or PENDING claim's due-by directly (a steward only). The due-by stays as set: a holiday
 * added later does not move it; overdue, the late charge, grace and the claim's period follow it. A claim in a
 * closed period, or a new due-by inside one, is refused. CLAIM_DUE_BY_SET is written, then the rollup of any
 * figures that moved.
 */
public class ApplyClaimDueBy {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimDueBy change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings,
            Out<ClaimResponse> claim) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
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
            throw new InvalidClaimException("Only a steward can set a claim's due-by.");
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String status = current.status();
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status)) {
            throw new InvalidClaimException("Only a DRAFT, OPEN or PENDING claim can have its due-by set; this one is "
                    + status + ".");
        }
        LocalDate old = LocalDate.parse(current.dueBy());
        ClosedPeriods.refuse(periods, id, current);
        ClosedPeriods.refuse(periods, id, change.dueBy());
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.setDueBy(id, cid, change.dueBy())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(status);
            throw new InvalidClaimException("A " + now + " claim cannot have its due-by set.");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        fields.add("old=" + old);
        fields.add("new=" + change.dueBy());
        audit.change("CLAIM_DUE_BY_SET", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
