package net.officefloor.hq.app.claim;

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
 * Move a DRAFT, OPEN or PENDING claim to another person on the sheet (by the roles the permission matrix allows; a steward unless set). It keeps its
 * date and, when numbered, takes the next number of the sequence it is numbered in (its old one is never used again), loses any figure a statement bound it to, and is listed as its new person's newest claim;
 * CLAIM_REASSIGNED is written, then the rollup of the figures that moved.
 */
public class ApplyClaimReassign {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimReassign change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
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
        if (!settings.allowed(id, "reassign", change.user())) {
            throw new InvalidClaimException("Your role (" + settings.roleOf(id, change.user())
                    + ") may not move a claim to another person on this sheet.");
        }
        String to = people.name(id, change.personId())
                .orElseThrow(() -> new InvalidClaimException("No such person on the sheet."));
        if (current.personId() == change.personId() && !change.bulk()) {
            throw new InvalidClaimException("The claim is already " + to + "'s.");
        }
        ClosedPeriods.refuse(periods, id, current);
        Retirement.refuse(people, id, change.personId(), java.time.LocalDate.parse(current.date()));
        String from = people.name(id, current.personId()).orElse("");
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.reassign(id, cid, change.personId())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("A " + now + " claim cannot be moved to another person.");
        }
        ClaimResponse moved = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        if (moved.number() != null && moved.personId() != current.personId()) {
            // moved to another person: the next number of its sequence; the old one is never used again
            ClaimNumbering.assignNext(id, cid, moved.dueBy(), sheets, claims, periods, settings);
            moved = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        }
        List<String> fields = new ArrayList<>(
                List.of("person=" + to, "amount=" + moved.amount(), "date=" + moved.date()));
        if (moved.number() != null) {
            fields.add("number=" + moved.number());
        }
        fields.add("from=" + from);
        fields.add("to=" + to);
        audit.change("CLAIM_REASSIGNED", id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(moved);
    }
}
