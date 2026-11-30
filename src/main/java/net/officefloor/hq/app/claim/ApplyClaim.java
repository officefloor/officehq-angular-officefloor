package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ValidClaim request, SheetRepository sheets, ClaimRepository claims, PersonRepository people, Audit audit,
            Rollup rollup, PeriodRepository periods, Out<ClaimResponse> claim)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        LocalDate date = request.date() == null ? today : request.date();
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, LocalDate.parse(current.date()));
        ClosedPeriods.refuse(periods, id, date);
        Rollup.Snapshot before = rollup.take(id);
        ClaimResponse edited = claims.update(id, cid, request.amount(), date, request.note())
                .orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        String name = people.name(id, edited.personId()).orElse("");
        if (edited.number() == null) {
            audit.change("CLAIM_EDITED", id, request.user(), "person=" + name, "amount=" + edited.amount(),
                    "date=" + edited.date());
        } else {
            audit.change("CLAIM_EDITED", id, request.user(), "person=" + name, "amount=" + edited.amount(),
                    "date=" + edited.date(), "number=" + edited.number());
        }
        rollup.record(id, request.user(), before);
        claim.set(edited);
    }
}
