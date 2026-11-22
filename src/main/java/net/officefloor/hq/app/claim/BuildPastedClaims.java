package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * A paste as one change: every line is checked (its person on the sheet, retirement, closed
 * periods, a reference already used on the sheet) before anything is written, so a refused line adds nothing and writes nothing to the
 * audit file. Then each line's DRAFT claim is added in order, as the claim form adds it.
 */
public class BuildPastedClaims {
    private record Planned(Person person, LocalDate date, ClaimChange claim) {
    }

    public void build(@Val PasteClaimsChange change, PersonRepository people, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates,
            Audit audit, Rollup rollup, Out<PastedClaims> out) throws InvalidClaimException {
        String sheetId = change.sheetId();
        LocalDate today = settings.newClaimDate(sheetId, sheets.find(sheetId).orElseThrow().today());
        List<Planned> planned = new ArrayList<>();
        for (PasteClaimsChange.Line line : change.lines()) {
            ClaimChange c = line.claim();
            LocalDate date = c.date() != null ? c.date() : today;
            try {
                Person person = people.findByNameOrAlias(sheetId, line.name())
                        .orElseThrow(() -> new InvalidClaimException(line.name() + " is not on the sheet"));
                Retirement.refuse(person, date);
                ClosedPeriods.refuse(periods, sheetId,
                        settings.dueBy(sheetId, person.gradeOn(date), person.terms(), date)); // also holds the sheet's row
                ClaimRules.refuseUsedRef(claims, sheetId, c.ref(), null);
                planned.add(new Planned(person, date, c));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.number() + ": " + e.getMessage());
            }
        }
        List<Claim> added = new ArrayList<>();
        for (Planned p : planned) {
            ClaimChange c = p.claim();
            Rollup.Snapshot before = rollup.snapshot(sheetId);
            Claim claim = claims.insert(sheetId, p.person().id(), c.amount(), p.date(), c.note(),
                    c.corrects(), settings.dueBy(sheetId, p.person().gradeOn(p.date()), p.person().terms(), p.date()), c.ref());
            ClaimLog.write(sheetId, claim.id(), change.user(), claims, people, rates, settings, sheets);
            claim = claims.find(sheetId, claim.id()).orElseThrow();
            claim = LateEntries.mark(sheetId, claim, periods, claims);
            audit.record(ClaimAudit.added(change.user(), p.person(), claim));
            LateEntries.audit(claim, change.user(), p.person(), audit);
            rollup.record(sheetId, change.user(), before);
            added.add(claim);
        }
        out.set(new PastedClaims(List.copyOf(added)));
    }
}
