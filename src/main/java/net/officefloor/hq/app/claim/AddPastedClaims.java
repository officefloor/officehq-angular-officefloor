package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.holiday.HolidayRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Takes each checked line in paste order: a line that adds a claim adds it exactly as the claim form does (due by
 * its date plus the terms of the person's grade on that date; CLAIM_ADDED), a line that updates a DRAFT edits it to
 * the line's amount (CLAIM_EDITED when that changes it); then the claim is opened by the signed-in user exactly as
 * the open button would (numbered, CLAIM_OPENED, then the figures it moved: ROLLUP, TOTALS). Any refusal the open
 * button would give (a closed period, a note required, a period's cap, a permission) refuses the whole paste: the
 * transaction is undone and the audit records held back are dropped. How many lines went through goes on.
 */
public class AddPastedClaims {
    public ClaimPasteResponse add(@Val PastedClaims pasted, @Val Sheet sheet, ClaimRepository repository,
            SettingsRepository settings, HttpServletRequest request, ClaimLog log, PersonRepository people,
            Audit audit, HolidayRepository holidays, PeriodRepository periods, SheetRepository sheets,
            RateRepository rates, Rollup rollup, ClaimLocks locks, PlatformTransactionManager transactions)
            throws InvalidClaimStatusException, ClaimInClosedPeriodException {
        String user = AuditLine.user(request);
        if (!settings.allowed(sheet.id(), user, "open")) {
            // Refused before any line is written: every pasted line is opened, which the user's role may not do.
            throw new InvalidClaimStatusException("Your role may not open a claim.");
        }
        audit.hold();
        try {
            // One database transaction for the whole paste, so a refused line undoes the lines written before it.
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                try {
                    for (PastedClaim line : pasted.lines()) {
                        Figures before = rollup.figures(sheet.id());
                        Claim claim = line.draft() == null ? add(line, sheet, repository, settings, user, log, people,
                                audit, holidays) : edit(line, repository, user, people, audit, locks);
                        ClosedPeriodGuard.check(sheet.id(), claim.dueBy(), periods);
                        NoteCheck.check(claim, repository, people, rates, settings, sheets);
                        Claim opened = OpenClaim.openOrReview(claim, repository, user, sheets, settings, periods,
                                people, rates);
                        log.record(opened, user);
                        ClaimAudit.recordOpened(audit, opened, user, people);
                        rollup.record(sheet.id(), user, before);
                    }
                } catch (InvalidClaimStatusException | ClaimInClosedPeriodException e) {
                    throw new Refused(e);
                }
            });
        } catch (Refused r) {
            audit.discard();
            if (r.getCause() instanceof InvalidClaimStatusException e) throw e;
            throw (ClaimInClosedPeriodException) r.getCause();
        } catch (RuntimeException e) {
            audit.discard();
            throw e;
        }
        audit.release();
        return new ClaimPasteResponse(pasted.lines().size());
    }

    private static Claim add(PastedClaim line, Sheet sheet, ClaimRepository repository, SettingsRepository settings,
            String user, ClaimLog log, PersonRepository people, Audit audit, HolidayRepository holidays) {
        ValidClaim valid = line.claim();
        Person person = line.person();
        LocalDate date = valid.dateOr(settings.newClaimDate(sheet));
        int terms = person.termsForNewClaim(settings);
        LocalDate dueBy = holidays.dueBy(sheet.id(), date, terms);
        Claim claim = repository.insertEntry(sheet.id(), person.id(), valid.amountCents(), date, valid.note(),
                valid.corrects(), dueBy, terms);
        if (valid.ref() != null) claim = repository.setRef(claim, valid.ref());
        log.record(claim, user);
        ClaimAudit.recordAdded(audit, claim, user, people);
        if (claim.lateEntry()) {
            ClaimAudit.record(audit, "LATE_ENTRY", claim, user, people);
        }
        return claim;
    }

    /** Edits the matched DRAFT to the line's amount (and its reference, when the line gives one), as the editor saves it. */
    private static Claim edit(PastedClaim line, ClaimRepository repository, String user, PersonRepository people,
            Audit audit, ClaimLocks locks) {
        Claim c = line.draft();
        ValidClaim valid = line.claim();
        String ref = valid.ref() != null ? valid.ref() : c.ref();
        boolean changed = valid.amountCents() != c.amountCents();
        if (!changed && java.util.Objects.equals(ref, c.ref())) return c;
        Claim updated = new Claim(c.id(), c.sheetId(), c.personId(), valid.amountCents(), c.date(), c.note(),
                c.status(), c.number(), c.settledDueCents(), c.openedBy(), c.stated(), c.statedDueCents(),
                c.corrects(), c.dueBy(), c.deferredUntil(), c.proofs(), c.splitFrom(), c.lateEntry(), c.remindedOn(),
                ref, c.tags(), c.mark());
        repository.update(updated);
        repository.setEditedBy(c.id(), user);
        locks.release(c.sheetId(), c.id());
        if (changed) ClaimAudit.record(audit, "CLAIM_EDITED", updated, user, people);
        return updated;
    }

    /** Carries a refusal out of the transaction (rolling it back) to be thrown again as it was. */
    private static final class Refused extends RuntimeException {
        Refused(Exception cause) {
            super(cause);
        }
    }
}
