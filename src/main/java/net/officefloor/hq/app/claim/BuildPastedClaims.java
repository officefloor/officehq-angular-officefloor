package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A paste as one change: every line is checked (its person on the sheet, retirement, closed
 * periods, a reference already used on the sheet, the claim it updates) before anything is written.
 * Then, in paste order, each line either adds its claim (as the claim form adds it) or, when its
 * person, date and note match one of the person's claims as they stood before the paste (neither
 * VOID nor DELETED), edits the newest such DRAFT to the line's amount; either way the claim is then
 * opened by the signed-in user exactly as the open button opens it. A line whose matches hold no
 * DRAFT, or any refusal the open button gives, refuses the whole paste: nothing is kept and nothing
 * is written to the audit file.
 */
public class BuildPastedClaims {
    /** A checked line: its person and date, its claim, and the DRAFT it updates (null: it adds one). */
    private record Planned(int number, Person person, LocalDate date, ClaimChange claim, Claim update) {
    }

    /** A refusal inside the paste's own transaction, carried out of it. */
    private static final class Refused extends RuntimeException {
        private final InvalidClaimException cause;

        Refused(InvalidClaimException cause) {
            super(cause.getMessage(), null, false, false);
            this.cause = cause;
        }
    }

    public void build(@Val PasteClaimsChange change, PersonRepository people, SheetRepository sheets,
            ClaimRepository claims, PeriodRepository periods, SettingsRepository settings, RateRepository rates,
            Audit audit, Rollup rollup, WatchRepository watches, PlatformTransactionManager transactions,
            Out<PastedClaims> out) throws InvalidClaimException {
        String sheetId = change.sheetId();
        LocalDate today = settings.newClaimDate(sheetId, sheets.find(sheetId).orElseThrow().today());
        List<Planned> planned = new ArrayList<>();
        Set<Long> taken = new HashSet<>();
        for (PasteClaimsChange.Line line : change.lines()) {
            ClaimChange c = line.claim();
            LocalDate date = c.date() != null ? c.date() : today;
            try {
                Person person = people.findByNameOrAlias(sheetId, line.name())
                        .orElseThrow(() -> new InvalidClaimException(line.name() + " is not on the sheet"));
                Retirement.refuse(person, date);
                Claim update = match(claims, sheetId, person, date, c.note(), taken);
                if (update == null) {
                    ClosedPeriods.refuse(periods, sheetId,
                            settings.dueBy(sheetId, person.gradeOn(date), person.termsOn(date), date)); // also holds the sheet's row
                    ClaimRules.refuseUsedRef(claims, sheetId, c.ref(), null);
                } else {
                    taken.add(update.id());
                    if (update.lockedBy() != null && !update.lockedBy().equals(change.user())) {
                        throw new InvalidClaimException("The claim is being edited by " + update.lockedBy());
                    }
                    if (claims.hasLines(update.id()) && claims.linesTotal(update.id()).compareTo(c.amount()) != 0) {
                        throw new InvalidClaimException("The claim's amount is the total of its lines, "
                                + claims.linesTotal(update.id()).toPlainString());
                    }
                    ClosedPeriods.refuse(periods, sheetId, update.periodDate());
                }
                planned.add(new Planned(line.number(), person, date, c, update));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.number() + ": " + e.getMessage());
            }
        }
        List<Claim> done = new ArrayList<>();
        audit.hold();
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                try {
                    for (Planned p : planned) {
                        try {
                            done.add(apply(p, change, claims, people, periods, settings, rates, sheets, audit, rollup, watches));
                        } catch (ClaimNotFoundException e) {
                            throw new InvalidClaimException("Line " + p.number() + ": the claim is no longer on the sheet");
                        } catch (InvalidClaimException e) {
                            throw new InvalidClaimException("Line " + p.number() + ": " + e.getMessage());
                        }
                    }
                } catch (InvalidClaimException e) {
                    status.setRollbackOnly();
                    throw new Refused(e);
                }
            });
            audit.release();
        } catch (Refused r) {
            throw r.cause;
        } finally {
            audit.discard(); // nothing held is left behind on this thread
        }
        out.set(new PastedClaims(List.copyOf(done)));
    }

    /** The newest DRAFT of the person's claims (neither VOID nor DELETED) with this date and note that no earlier line
     *  took; null when none of their claims match; refused when the matches hold no such DRAFT. */
    private static Claim match(ClaimRepository claims, String sheetId, Person person, LocalDate date, String note,
            Set<Long> taken) throws InvalidClaimException {
        String want = note == null ? "" : note.trim();
        boolean matched = false;
        for (Claim claim : claims.listForPerson(sheetId, person.id())) { // newest first
            if (claim.status() == ClaimStatus.VOID || claim.status() == ClaimStatus.DELETED
                    || !Objects.equals(claim.date(), date) || !want.equals(claim.note() == null ? "" : claim.note().trim())) {
                continue;
            }
            matched = true;
            if (claim.status() == ClaimStatus.DRAFT && !taken.contains(claim.id())) {
                return claim;
            }
        }
        if (matched) {
            throw new InvalidClaimException("The matching claim of " + person.name() + " on " + date
                    + " is not a DRAFT, so it cannot be updated");
        }
        return null;
    }

    /** Add the line's claim or edit the DRAFT it matches, then open it as the open button does. */
    private static Claim apply(Planned p, PasteClaimsChange change, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, RateRepository rates, SheetRepository sheets,
            Audit audit, Rollup rollup, WatchRepository watches) throws InvalidClaimException, ClaimNotFoundException {
        String sheetId = change.sheetId();
        ClaimChange c = p.claim();
        long id;
        if (p.update() == null) {
            Rollup.Snapshot before = rollup.snapshot(sheetId);
            Claim claim = claims.insert(sheetId, p.person().id(), c.amount(), p.date(), c.note(),
                    c.corrects(), settings.dueBy(sheetId, p.person().gradeOn(p.date()), p.person().termsOn(p.date()), p.date()), c.ref());
            ClaimLog.write(sheetId, claim.id(), change.user(), claims, people, rates, settings, sheets);
            claim = claims.find(sheetId, claim.id()).orElseThrow();
            claim = LateEntries.mark(sheetId, claim, periods, claims);
            audit.record(ClaimAudit.added(change.user(), p.person(), claim));
            LateEntries.audit(claim, change.user(), p.person(), audit);
            rollup.record(sheetId, change.user(), before);
            id = claim.id();
        } else {
            id = p.update().id();
            if (p.update().amount().compareTo(c.amount()) != 0) {
                Rollup.Snapshot before = rollup.snapshot(sheetId);
                if (!claims.setDraftAmount(sheetId, id, c.amount())) {
                    throw new InvalidClaimException("Only a DRAFT claim can be edited");
                }
                claims.setEditedBy(sheetId, id, change.user());
                Claim claim = claims.find(sheetId, id).orElseThrow();
                audit.record(ClaimAudit.line("CLAIM_EDITED", change.user(), p.person(), claim));
                rollup.record(sheetId, change.user(), before);
            }
        }
        return ClaimTransition.apply(String.valueOf(id),
                new ClaimStatusChange(sheetId, change.user(), ClaimStatus.Action.OPEN),
                claims, people, rates, periods, settings, sheets, audit, rollup, watches);
    }
}
