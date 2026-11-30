package net.officefloor.hq.app.paste;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimRefs;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.LateEntries;
import net.officefloor.hq.app.claim.ClosedPeriods;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.Retirement;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * One change: every line is checked against the sheet (its person, closed periods, retirement) before
 * any claim is added, so a refused paste stores nothing and audits nothing.
 */
public class BuildPasteClaims {
    private record Checked(PasteLine line, PersonResponse person, LocalDate date) {
    }

    public void build(@PathVariable("sheetId") String sheetId, @Val ValidPasteClaims request, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods, net.officefloor.hq.app.settings.SettingsRepository settings, Audit audit, Rollup rollup,
            Out<PastedClaims> out) throws SheetNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = settings.newClaimDate(id, sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id)));
        List<Checked> checked = new ArrayList<>();
        for (PasteLine line : request.lines()) {
            PersonResponse person = people.findByName(id, line.name()).orElseThrow(() -> ValidatePasteClaims
                    .refused(line.line(), "no one named " + line.name() + " is on the sheet."));
            LocalDate date = line.date() == null ? today : line.date();
            try {
                ClosedPeriods.refuse(periods, id, claims.dueByFor(id, person.id(), date));
                Retirement.refuse(people, id, person.id(), date);
                ClaimRefs.refuseTakenRef(claims, id, line.ref(), 0);
            } catch (InvalidClaimException e) {
                throw ValidatePasteClaims.refused(line.line(), e.getMessage());
            }
            checked.add(new Checked(line, person, date));
        }
        List<ClaimResponse> added = new ArrayList<>();
        for (Checked c : checked) {
            Rollup.Snapshot before = rollup.take(id);
            ClaimResponse claim = claims.add(id, c.person().id(), c.line().amount(), c.date(), c.line().note(), null,
                    c.line().ref());
            audit.change("CLAIM_ADDED", id, request.user(), ClaimRefs.addedFields(c.person().name(), claim));
            LateEntries.record(periods, claims, audit, id, request.user(), c.person().name(), claim);
            claims.log(id, claim.id(), request.user());
            rollup.record(id, request.user(), before);
            added.add(claims.find(id, claim.id()).orElse(claim));
        }
        out.set(new PastedClaims(added.size(), List.copyOf(added)));
    }
}
