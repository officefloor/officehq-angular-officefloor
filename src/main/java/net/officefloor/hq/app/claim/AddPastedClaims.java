package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Takes each checked line in, in the order pasted, and opens its claim as the open button would. A line
 * naming a person, date and note that match one of their claims as they stood before the paste (not void
 * or deleted; never a claim another line of the paste added) updates that claim: the newest matching
 * DRAFT (not already taken by an earlier line) is edited to the line's amount (CLAIM_EDITED when it
 * changes) and opened; a line whose matches hold no such DRAFT refuses the paste. Any other line adds a
 * draft claim (CLAIM_ADDED) and opens it. Each opening takes the sheet's next number and is recorded as
 * a single opening is: its CLAIM_OPENED line, then the figures it moved.
 *
 * <p>All or nothing: the lines run in their own transaction with their audit lines held back; a line
 * refused (any refusal the open button gives: a note required, a period's cap, a permission) rolls every
 * write back and drops the held lines, so a refused paste writes nothing to the store or the audit file.
 */
public class AddPastedClaims {

    /** Carries a refusal out of the transaction, so the transaction rolls back. */
    private static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Refused(InvalidClaimException cause) {
            super(cause);
        }
    }

    public void add(@Val ValidPaste request, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, PlatformTransactionManager transactions,
            Out<PastedClaims> added) throws InvalidClaimException {
        if (request.lines().isEmpty()) {
            added.set(new PastedClaims(List.of()));
            return;
        }
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        audit.hold();
        PastedClaims result;
        try {
            result = tx.execute(status -> {
                try {
                    return paste(request, claims, periods, settings, audit, rollup);
                } catch (InvalidClaimException e) {
                    throw new Refused(e);
                }
            });
        } catch (Refused e) {
            audit.discard();
            throw (InvalidClaimException) e.getCause();
        } catch (RuntimeException | Error e) {
            audit.discard();
            throw e;
        }
        audit.release();
        added.set(result);
    }

    private static PastedClaims paste(ValidPaste request, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup) throws InvalidClaimException {
        // The claims each line may match, as they stood before the paste.
        List<List<Claim>> matches = new ArrayList<>();
        for (var line : request.lines()) {
            List<Claim> found = new ArrayList<>();
            for (Claim c : claims.listOfPerson(line.claim().sheetId(), line.person().id())) {
                if (c.status() == ClaimStatus.VOID || c.status() == ClaimStatus.DELETED) continue;
                if (!line.date().equals(c.date())) continue;
                if (!Objects.equals(note(line.claim().note()), note(c.note()))) continue;
                found.add(c);
            }
            matches.add(found);
        }
        Set<Long> taken = new HashSet<>();
        List<Claim> opened = new ArrayList<>();
        for (int i = 0; i < request.lines().size(); i++) {
            var line = request.lines().get(i);
            var c = line.claim();
            String at = "Line " + (i + 1) + ": ";
            Claim claim;
            try {
                if (!matches.get(i).isEmpty()) {
                    // Newest first: the first DRAFT not taken by an earlier line.
                    Claim draft = matches.get(i).stream()
                            .filter(m -> m.status() == ClaimStatus.DRAFT && !taken.contains(m.id()))
                            .findFirst()
                            .orElseThrow(() -> new InvalidClaimException(line.person().name()
                                    + " already has a claim on " + line.date() + " with this note that is not a draft:"
                                    + " it cannot be updated."));
                    taken.add(draft.id());
                    claim = edit(draft, c, claims, periods, audit);
                } else {
                    claim = claims.insert(c.sheetId(), line.person().id(), c.amount(), line.date(), c.note(), c.user(),
                            null, c.ref(), null);
                    claims.log(claim, c.user());
                    ClaimResponse response = ClaimResponse.from(claim);
                    audit.record(ClaimAudit.added(c, response, claims));
                    if (claim.lateEntry()) {
                        audit.record(ClaimAudit.line("LATE_ENTRY", c, response, claims));
                    }
                }
                opened.add(open(claim, c.user(), claims, periods, settings, audit, rollup));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(at + e.getMessage());
            }
        }
        return new PastedClaims(List.copyOf(opened));
    }

    /** Edits the matched draft to the line's amount (as the claim editor would), recording CLAIM_EDITED when it changes. */
    private static Claim edit(Claim draft, ValidClaim c, ClaimRepository claims, PeriodRepository periods, Audit audit)
            throws InvalidClaimException {
        ClosedPeriods.refuse(periods, draft.sheetId(), draft.dueBy());
        if (c.amount().compareTo(draft.amount()) == 0) return draft;
        String lockedBy = claims.lockedBy(draft.sheetId(), draft.id());
        if (lockedBy != null && !lockedBy.equals(c.user())) {
            throw new InvalidClaimException(ApplyLock.lockedRefusal(lockedBy));
        }
        if (claims.hasLines(draft.sheetId(), draft.id())) {
            throw new InvalidClaimException("This claim has lines: its amount is their total, "
                    + draft.amount().setScale(2).toPlainString() + ". Add a line to change it.");
        }
        Claim edited = new Claim(draft.id(), draft.sheetId(), draft.personId(), c.amount(), draft.date(),
                draft.note(), draft.status(), draft.number(), draft.settledDue(), draft.openedBy(), draft.stated(),
                draft.statedDue(), draft.corrects(), draft.dueBy(), draft.deferredUntil(), draft.proofs(),
                draft.splitFrom(), draft.lateEntry(), draft.ref(), draft.tags(), draft.held());
        if (!claims.update(edited)) {
            throw new InvalidClaimException(ApplyClaim.refusal(claims.find(draft.sheetId(), draft.id())
                    .map(Claim::status).orElse(ClaimStatus.VOID)));
        }
        claims.markEdited(draft.sheetId(), draft.id(), c.user());
        audit.record(ClaimAudit.line("CLAIM_EDITED", c, ClaimResponse.from(edited, claims), claims));
        return edited;
    }

    /** Opens the claim exactly as the open button would, refusing what it refuses. */
    private static Claim open(Claim claim, String user, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup) throws InvalidClaimException {
        ValidStatusChange change = new ValidStatusChange(claim.sheetId(), user, ClaimStatus.Action.OPEN, null);
        ClosedPeriods.refuse(periods, claim.sheetId(), claim.dueBy());
        ApplyStatusChange.refuse(change, claim, claims, settings);
        boolean review = ApplyStatusChange.goesToReview(claim, claims, settings);
        ClaimStatus to = review ? ClaimStatus.REVIEW : ClaimStatus.OPEN;
        if (!claims.updateStatus(claim.withStatus(to, claim.number()), claim.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        Claim changed = (review ? claim.withStatus(to, claim.number())
                : claim.withStatus(to, claims.nextNumber(claim.sheetId(), claim.dueBy()))).withOpenedBy(user);
        claims.updateNumber(changed);
        claims.log(changed, user);
        ClaimResponse response = ClaimResponse.from(changed, claims);
        audit.record(ClaimAudit.line(review ? "CLAIM_REVIEW" : ClaimStatus.Action.OPEN.event, claim.sheetId(), user, response,
                changed.number(), claims));
        rollup.record(claim.sheetId(), user);
        return changed;
    }

    private static String note(String note) {
        return note == null ? "" : note.strip();
    }
}
