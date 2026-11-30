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
 * Re-date an OPEN or PENDING claim (a steward only). Its due-by stays as it was fixed and a figure a
 * statement bound it to stays bound; as a claim belongs to the period its due-by falls in, its period (and so
 * its number) stays as it was. A date after the person's retirement, or a claim whose due-by falls in a closed
 * period, is refused. CLAIM_REDATED is written, then the rollup of any figures that moved.
 */
public class ApplyClaimRedate {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimRedate change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings,
            Out<ClaimResponse> claim) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()))) {
            throw new InvalidClaimException("Only a steward can re-date a claim.");
        }
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (!"OPEN".equals(current.status()) && !"PENDING".equals(current.status())) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be re-dated; this one is "
                    + current.status() + ".");
        }
        LocalDate old = LocalDate.parse(current.date());
        ClosedPeriods.refuse(periods, id, current);
        Retirement.refuse(people, id, current.personId(), change.date());
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.redate(id, cid, change.date())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("A " + now + " claim cannot be re-dated.");
        }
        // the due-by, and so the period and its number, are left as they were
        String number = current.number();
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (number != null) {
            fields.add("number=" + number);
        }
        fields.add("old=" + old);
        fields.add("new=" + change.date());
        audit.change("CLAIM_REDATED", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
