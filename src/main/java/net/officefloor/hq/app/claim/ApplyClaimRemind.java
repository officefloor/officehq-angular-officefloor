package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Reminds an OPEN or PENDING claim: sets its reminded date to the sheet's today and writes REMIND. A claim in
 * any other status, or one already reminded on the sheet's today, is refused and nothing is written. While the
 * sheet has an escalation gap, a reminder at least that many days after the previous one also writes ESCALATE,
 * once per claim ever.
 */
public class ApplyClaimRemind {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimRemind change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            net.officefloor.hq.app.settings.SettingsRepository settings,
            Audit audit, Out<ClaimResponse> claim)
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
        java.util.Optional<LocalDate> previous = claims.lockReminded(id, cid);
        // locks the claim row, and only while it is OPEN or PENDING and not yet reminded today
        if (!claims.remind(id, cid, today)) {
            ClaimResponse now = claims.find(id, cid).orElse(current);
            if (!"OPEN".equals(now.status()) && !"PENDING".equals(now.status())) {
                throw new InvalidClaimException(
                        "Only an OPEN or PENDING claim can be reminded; this one is " + now.status() + ".");
            }
            throw new InvalidClaimException("The claim was already reminded on " + today + ".");
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (changed.number() != null) {
            fields.add("number=" + changed.number());
        }
        audit.change("REMIND", id, change.user(), fields.toArray(String[]::new));
        // escalates once ever when the previous reminder was at least the sheet's escalation gap before today
        Integer gap = settings.escalateAfter(id).orElse(null);
        if (gap != null && previous.isPresent()
                && java.time.temporal.ChronoUnit.DAYS.between(previous.get(), today) >= gap
                && claims.escalate(id, cid)) {
            audit.change("ESCALATE", id, change.user(), fields.toArray(String[]::new));
        }
        claim.set(changed);
    }
}
