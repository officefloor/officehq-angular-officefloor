package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pastes claims, each arriving OPEN, in line order, to the person of the sheet with that name (as names are compared).
 * A line whose person, date and note match one of that person's claims as they stood before the paste (not VOID or
 * DELETED) updates the newest matching DRAFT to the line's amount (CLAIM_EDITED when it changes) instead of adding a
 * claim; a line whose matches include no DRAFT is refused. Every other line adds a DRAFT (CLAIM_ADDED). Each claim is
 * then opened by the signed-in user exactly as the open button would (numbered in paste order, CLAIM_OPENED and the
 * rollup lines). One change: any refusal refuses the whole paste — nothing is stored and no audit record written.
 */
public class BuildPasteClaims {
    /** A checked line: its person, claim and date, and the DRAFT it updates (null: it adds a claim). */
    private record Planned(long personId, ValidClaim claim, LocalDate date, Long draftId) {
    }

    public void build(@PathVariable("sheetId") String sheetId, @Val ValidPaste paste,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            PlatformTransactionManager transactions, Out<Sheet> sheet) throws InvalidSheetIdException, ClosedPeriodException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        LocalDate today = repository.claimDefaultDate(id); // a blank date takes the entry date while set
        String by = user == null ? "" : user.trim();
        // check every line, and find the DRAFT each updates, against the claims as they stood before the paste
        List<Planned> planned = new ArrayList<>();
        Set<Long> taken = new HashSet<>();
        int n = 0;
        for (PastedClaim line : paste.lines()) {
            n++;
            String where = "Line " + n + ": ";
            Long pid = repository.personIdByName(id, line.name());
            if (pid == null) {
                throw new InvalidClaimException(where + "No person named " + line.name() + " on this sheet");
            }
            LocalDate date = line.claim().date() == null ? today : line.claim().date();
            List<Map.Entry<Long, ClaimStatus>> matches = repository.matchingClaims(id, pid, date, line.claim().note());
            Long draftId = null;
            if (!matches.isEmpty()) {
                boolean anyDraft = false;
                for (Map.Entry<Long, ClaimStatus> m : matches) {
                    if (m.getValue() == ClaimStatus.DRAFT) {
                        anyDraft = true;
                        if (!taken.contains(m.getKey())) {
                            draftId = m.getKey();
                            break;
                        }
                    }
                }
                if (draftId == null) {
                    throw new InvalidClaimException(where + (anyDraft
                            ? "The DRAFT claim this line matches is already updated by an earlier line"
                            : "This line matches a claim of " + line.name() + " that is not a DRAFT"));
                }
                taken.add(draftId);
                String lockedBy = repository.claimLockedBy(id, draftId);
                if (lockedBy != null && !lockedBy.equalsIgnoreCase(by)) {
                    throw new InvalidClaimException(where + "This claim is being edited by " + lockedBy);
                }
                BigDecimal lineTotal = repository.claimLineTotal(id, draftId);
                if (lineTotal != null && lineTotal.compareTo(line.claim().amount()) != 0) {
                    throw new InvalidClaimException(where + "This claim's amount is the total of its lines ("
                            + lineTotal + "); it cannot be typed");
                }
            } else {
                try {
                    repository.checkOpenPeriod(id, repository.dueByFor(id, pid, date));
                } catch (ClosedPeriodException e) {
                    throw new InvalidClaimException(where + e.getMessage());
                }
                if (line.claim().ref() != null && repository.refInUse(id, line.claim().ref(), null)) {
                    throw new InvalidClaimException(where + "The reference " + line.claim().ref()
                            + " is already used on this sheet");
                }
            }
            try {
                repository.checkNotRetired(id, pid, date);
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(where + e.getMessage());
            }
            planned.add(new Planned(pid, line.claim(), date, draftId));
        }
        // then add or update and open each in turn, within a savepoint rolled back when any of it is refused; the
        // records are held back until all of it went through
        TransactionTemplate savepoint = new TransactionTemplate(transactions);
        savepoint.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        audit.hold();
        boolean done = false;
        try {
            savepoint.executeWithoutResult(status -> {
                try {
                    store(id, user, by, planned, audit, repository);
                } catch (InvalidClaimException e) {
                    throw new Refused(e); // rolls the savepoint back
                }
            });
            done = true;
        } catch (Refused r) {
            throw r.refusal;
        } finally {
            if (done) {
                audit.release();
            } else {
                audit.discard();
            }
        }
        sheet.set(repository.find(id));
    }

    /** Adds (or updates the matched DRAFT of) each checked line and opens it as the open button would, in order. */
    private static void store(String id, String user, String by, List<Planned> planned, SheetAudit audit,
            SheetRepository repository) throws InvalidClaimException {
        int n = 0;
        for (Planned p : planned) {
            n++;
            String where = "Line " + n + ": ";
            long cid;
            if (p.draftId() == null) {
                cid = repository.addClaim(id, p.personId(), p.claim().amount(), p.date(), p.claim().note(), null,
                        p.claim().ref());
                repository.logClaimStatus(id, cid, user);
                String name = repository.personName(id, p.personId());
                audit.claimAdded(id, user, name, p.claim().amount(), p.date(), p.claim().ref());
                if (repository.lateEntry(id, cid)) {
                    audit.lateEntry(id, user, name, p.claim().amount(), p.date());
                }
            } else {
                cid = p.draftId();
                StoredClaim was = repository.claim(id, cid);
                if (was.amount().compareTo(p.claim().amount()) != 0) {
                    Sheet before = repository.find(id);
                    try {
                        repository.checkOpenPeriod(id, was.dueBy());
                    } catch (ClosedPeriodException e) {
                        throw new InvalidClaimException(where + e.getMessage());
                    }
                    if (!repository.setDraftAmount(id, cid, p.claim().amount())) {
                        throw new InvalidClaimException(where + "Only a DRAFT claim can be edited");
                    }
                    repository.setEditedBy(id, cid, by);
                    audit.claimEdited(id, user, was.person(), p.claim().amount(), p.date(), was.number());
                    audit.rollup(id, user, before, repository.find(id));
                }
            }
            try {
                ApplyClaimStatus.change(id, cid, new ClaimAction(ClaimAction.Kind.OPEN, null), user, audit,
                        repository);
            } catch (ClaimNotFoundException | InvalidClaimStatusException | ClosedPeriodException e) {
                throw new InvalidClaimException(where + e.getMessage());
            }
        }
    }

    /** Carries a refusal out of the savepoint, rolling it back. */
    private static final class Refused extends RuntimeException {
        final transient InvalidClaimException refusal;

        Refused(InvalidClaimException refusal) {
            super(refusal.getMessage(), refusal);
            this.refusal = refusal;
        }
    }
}
