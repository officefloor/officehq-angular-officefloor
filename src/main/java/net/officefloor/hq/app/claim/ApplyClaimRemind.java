package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import java.time.temporal.ChronoUnit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Remind an OPEN or PENDING claim: its reminded date becomes the sheet's today and REMIND ... is written.
 * When the sheet has an escalate-after gap and the claim's previous reminder was at least that many days before the
 * sheet's today, the claim also escalates: ESCALATE ... follows the REMIND line, once per claim ever.
 * A claim in any other status, or one already reminded on the sheet's today, is refused, changing nothing.
 */
public class ApplyClaimRemind {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimRemindChange change,
            ClaimRepository claims, PersonRepository people, SheetRepository sheets, SettingsRepository settings,
            Audit audit, Out<Claim> claimOut) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!before.status().isOpen()) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be reminded");
        }
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        if (today.equals(before.remindedOn()) || !claims.remind(sheetId, id, today)) {
            throw new InvalidClaimException("The claim was already reminded today (" + today + ")");
        }
        Claim claim = claims.find(sheetId, id).orElseThrow();
        Person person = people.find(sheetId, claim.personId()).orElseThrow();
        audit.record(ClaimAudit.line("REMIND", change.user(), person, claim));
        LocalDate previous = before.remindedOn();
        Integer gap = settings.escalateAfter(sheetId).orElse(null);
        if (gap != null && previous != null && ChronoUnit.DAYS.between(previous, today) >= gap
                && claims.escalate(sheetId, id)) {
            audit.record(ClaimAudit.line("ESCALATE", change.user(), person, claim));
        }
        claimOut.set(claim);
    }
}
