package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.Watchers;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Re-settles a SETTLED claim: freezes its due again at its live figure (bound by no statement) with
 * today's late charge, logs a SETTLED line and writes CLAIM_RESETTLED with the old and new figures.
 */
public class ApplyClaimResettle {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimResettle change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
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
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()))) {
            throw new InvalidClaimException("Only a steward can re-settle a claim.");
        }
        ClosedPeriods.refuse(periods, id, LocalDate.parse(current.date()));
        Rollup.Snapshot before = rollup.take(id);
        // locks the claim row, and only while it is still SETTLED
        if (!claims.changeStatus(id, cid, List.of("SETTLED"), "SETTLED")) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("Only a SETTLED claim can be re-settled; this one is " + now + ".");
        }
        String old = claims.find(id, cid).map(ClaimResponse::settledDue).orElse(null);
        claims.freezeDue(id, cid, true);
        claims.log(id, cid, change.user());
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        fields.add("old=" + (old == null ? "n/a" : old));
        fields.add("new=" + (changed.settledDue() == null ? "n/a" : changed.settledDue()));
        audit.change("CLAIM_RESETTLED", id, change.user(), fields.toArray(String[]::new));
        Watchers.notify(people, audit, id, change.user(), changed.personId(), name, changed.number());
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
