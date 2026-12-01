package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class BuildClaim {
    public void build(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidClaim request, SheetRepository sheets, PersonRepository people, ClaimRepository claims,
            PeriodRepository periods, net.officefloor.hq.app.settings.SettingsRepository settings, Audit audit, Rollup rollup, Out<ClaimResponse> claim)
            throws SheetNotFoundException, PersonNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        String name = people.name(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        LocalDate date = request.date() == null ? settings.newClaimDate(id, today) : request.date();
        ClosedPeriods.refuse(periods, id, claims.dueByFor(id, pid, date));
        Retirement.refuse(people, id, pid, date);
        Corrections.refuse(claims, id, pid, request.corrects(), request.amount(), 0);
        ClaimRefs.refuseTakenRef(claims, id, request.ref(), 0);
        Rollup.Snapshot before = rollup.take(id);
        ClaimResponse added = claims.add(id, pid, request.amount(), date, request.note(), request.corrects(),
                request.ref(), request.tags());
        audit.change("CLAIM_ADDED", id, request.user(), ClaimRefs.addedFields(name, added));
        LateEntries.record(periods, claims, audit, id, request.user(), name, added);
        claims.log(id, added.id(), request.user());
        rollup.record(id, request.user(), before);
        claim.set(claims.find(id, added.id()).orElse(added));
    }
}
