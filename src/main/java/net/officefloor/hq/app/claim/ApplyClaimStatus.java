package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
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

public class ApplyClaimStatus {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimStatusChange change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, java.time.LocalDate.parse(current.date()));
        if ("SETTLED".equals(change.to()) && "OPEN".equals(current.status())
                && change.user().equals(current.openedBy())) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it.");
        }
        if ("SETTLED".equals(change.to()) && "OPEN".equals(current.status())
                && !SettingsRepository.STEWARD.equals(settings.roleOf(id, change.user()))) {
            BigDecimal limit = settings.clerkLimit(id).orElse(null);
            BigDecimal due = claims.due(id, cid);
            if (limit != null && due != null && due.compareTo(limit) > 0) {
                throw new InvalidClaimException("A clerk can settle a claim only when its due is at or below the clerk limit ("
                        + limit.toPlainString() + ").");
            }
        }
        Rollup.Snapshot before = rollup.take(id);
        if (!claims.changeStatus(id, cid, change.from(), change.to())) {
            String now = claims.find(id, cid).map(ClaimResponse::status).orElse(current.status());
            throw new InvalidClaimException("A " + now + " claim cannot be made " + change.to() + ".");
        }
        // the claim row is now locked by this transaction, so its number can be read and changed safely
        String number = claims.find(id, cid).map(ClaimResponse::number).orElse(null);
        if ("OPEN".equals(change.to())) {
            java.time.LocalDate today = sheets.today(id).orElse(null);
            java.time.LocalDate from = settings.periodNumberingFrom(id).orElse(null);
            if (from != null && today != null && !today.isBefore(from)) {
                String period = periods.containing(id, java.time.LocalDate.parse(current.date()));
                number = period == null ? claims.assignPeriodNumber(id, cid, "x", "X")
                        : claims.assignPeriodNumber(id, cid, "p:" + period.toLowerCase(java.util.Locale.ROOT), period);
            } else {
                number = claims.assignNumber(id, cid);
            }
            claims.setOpenedBy(id, cid, change.user());
        } else if ("SETTLED".equals(change.to())) {
            claims.freezeDue(id, cid);
        }
        ClaimResponse changed = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, changed.personId()).orElse("");
        List<String> fields = new ArrayList<>(
                List.of("person=" + name, "amount=" + changed.amount(), "date=" + changed.date()));
        if (number != null) {
            fields.add("number=" + number);
        }
        if ("SETTLED".equals(changed.status())) {
            fields.add("due=" + (changed.settledDue() == null ? "n/a" : changed.settledDue()));
        }
        audit.change(change.event(), id, change.user(), fields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        claim.set(changed);
    }
}
