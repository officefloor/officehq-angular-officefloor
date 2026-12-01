package net.officefloor.hq.app.paste;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimOpening;
import net.officefloor.hq.app.claim.ClaimNotFoundException;
import net.officefloor.hq.app.claim.ClaimRefs;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.ClosedPeriods;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.LateEntries;
import net.officefloor.hq.app.claim.Retirement;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * One change: every line is checked against the sheet (its person, closed periods, retirement, a matching
 * claim) before anything is written; then, line by line in paste order, the claim is added (or the matching
 * DRAFT is edited to the line's amount) and opened exactly as the open button would. All or nothing: the
 * paste runs in a savepoint with its audit lines held back, so any refusal rolls back every line before it
 * and writes nothing.
 */
public class BuildPasteClaims {
    /** A checked line: its person, its date, and the DRAFT it updates (null: a claim is added). */
    private record Checked(PasteLine line, PersonResponse person, LocalDate date, ClaimResponse draft) {
    }

    public void build(@PathVariable("sheetId") String sheetId, @Val ValidPasteClaims request, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods, SettingsRepository settings,
            Audit audit, Rollup rollup, PlatformTransactionManager transactions, Out<PastedClaims> out)
            throws SheetNotFoundException, InvalidClaimException, ClaimNotFoundException {
        String id = sheetId.trim();
        TransactionTemplate pasteTx = new TransactionTemplate(transactions);
        pasteTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        audit.hold();
        try {
            PastedClaims pasted = pasteTx.execute(status -> {
                try {
                    return paste(id, request, sheets, people, claims, periods, settings, audit, rollup);
                } catch (SheetNotFoundException | ClaimNotFoundException | InvalidClaimException refused) {
                    throw new Refused(refused);
                }
            });
            audit.release();
            out.set(pasted);
        } catch (Refused refused) {
            Exception cause = (Exception) refused.getCause();
            if (cause instanceof SheetNotFoundException e) {
                throw e;
            } else if (cause instanceof ClaimNotFoundException e) {
                throw e;
            }
            throw (InvalidClaimException) cause;
        } finally {
            audit.drop();
        }
    }

    private static PastedClaims paste(String id, ValidPasteClaims request, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods, SettingsRepository settings,
            Audit audit, Rollup rollup) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        LocalDate today = settings.newClaimDate(id, sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id)));
        // the claims as they stood before the paste: lines of one paste never match each other
        java.util.Map<Long, List<ClaimResponse>> before = new java.util.HashMap<>();
        List<Checked> checked = new ArrayList<>();
        for (PasteLine line : request.lines()) {
            PersonResponse person = people.findByName(id, line.name()).orElseThrow(() -> ValidatePasteClaims
                    .refused(line.line(), "no one named " + line.name() + " is on the sheet."));
            LocalDate date = line.date() == null ? today : line.date();
            List<ClaimResponse> theirs = before.computeIfAbsent(person.id(), p -> claims.listOf(id, p));
            ClaimResponse draft = null;
            boolean matched = false;
            for (ClaimResponse c : theirs) { // newest first
                if ("VOID".equals(c.status()) || "DELETED".equals(c.status())) {
                    continue;
                }
                String note = c.note() == null ? "" : c.note().trim();
                if (!date.toString().equals(c.date()) || !note.equals(line.note())) {
                    continue;
                }
                matched = true;
                if ("DRAFT".equals(c.status())) {
                    draft = c;
                    break;
                }
            }
            if (matched && draft == null) {
                throw ValidatePasteClaims.refused(line.line(), "the matching claim for " + person.name() + " on "
                        + date + " is no longer a DRAFT.");
            }
            try {
                if (draft == null) {
                    ClosedPeriods.refuse(periods, id, claims.dueByFor(id, person.id(), date));
                    ClaimRefs.refuseTakenRef(claims, id, line.ref(), 0);
                } else {
                    ClosedPeriods.refuse(periods, id, draft);
                    ClaimRefs.refuseTakenRef(claims, id, line.ref(), draft.id());
                    if (draft.lockedBy() != null && !draft.lockedBy().equals(request.user())) {
                        throw new InvalidClaimException("The claim is being edited by " + draft.lockedBy() + ".");
                    }
                    if (new BigDecimal(draft.amount()).compareTo(line.amount()) != 0 && claims.hasLines(id, draft.id())) {
                        throw new InvalidClaimException(
                                "The claim has lines: its amount is their total, " + draft.amount() + ".");
                    }
                }
                Retirement.refuse(people, id, person.id(), date);
            } catch (InvalidClaimException e) {
                throw ValidatePasteClaims.refused(line.line(), e.getMessage());
            }
            checked.add(new Checked(line, person, date, draft));
        }
        List<ClaimResponse> done = new ArrayList<>();
        for (Checked c : checked) {
            long cid;
            if (c.draft() == null) {
                Rollup.Snapshot snapshot = rollup.take(id);
                ClaimResponse claim = claims.add(id, c.person().id(), c.line().amount(), c.date(), c.line().note(),
                        null, c.line().ref());
                audit.change("CLAIM_ADDED", id, request.user(), ClaimRefs.addedFields(c.person().name(), claim));
                LateEntries.record(periods, claims, audit, id, request.user(), c.person().name(), claim);
                claims.log(id, claim.id(), request.user());
                rollup.record(id, request.user(), snapshot);
                cid = claim.id();
            } else {
                ClaimResponse draft = c.draft();
                cid = draft.id();
                String ref = c.line().ref() == null ? draft.ref() : c.line().ref();
                boolean amountChanged = new BigDecimal(draft.amount()).compareTo(c.line().amount()) != 0;
                if (amountChanged || !java.util.Objects.equals(ref, draft.ref())) {
                    Rollup.Snapshot snapshot = rollup.take(id);
                    ClaimResponse edited = claims.update(id, cid, c.line().amount(), LocalDate.parse(draft.date()),
                            draft.note(), draft.corrects(), ref, draft.tags())
                            .orElseThrow(() -> ValidatePasteClaims.refused(c.line().line(),
                                    "the matching claim is no longer a DRAFT."));
                    claims.setEditedBy(id, cid, request.user());
                    if (amountChanged) {
                        audit.change("CLAIM_EDITED", id, request.user(), "person=" + c.person().name(),
                                "amount=" + edited.amount(), "date=" + edited.date());
                    }
                    rollup.record(id, request.user(), snapshot);
                }
            }
            try {
                done.add(ClaimOpening.open(id, cid, request.user(), sheets, claims, people, audit, rollup, periods,
                        settings));
            } catch (InvalidClaimException e) {
                throw ValidatePasteClaims.refused(c.line().line(), e.getMessage());
            }
        }
        return new PastedClaims(done.size(), List.copyOf(done));
    }

    /** A line refused inside the paste's savepoint: unchecked, so the savepoint rolls back. */
    private static final class Refused extends RuntimeException {
        Refused(Exception cause) {
            super(cause);
        }
    }
}
