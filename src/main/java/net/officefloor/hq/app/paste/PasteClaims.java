package net.officefloor.hq.app.paste;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimLockStore;
import net.officefloor.hq.app.claim.ClaimLockedException;
import net.officefloor.hq.app.claim.ClaimNotDraftException;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/paste: an OPEN claim per pasted line, in order, for the named person. Each line is
 * checked (person on the sheet, period open, person not retired before the date) and then, in paste order, its
 * claim is added and opened by the signed-in user exactly as the open button would (so numbered in paste order).
 * A line whose person, date and note match one of the person's claims as they stood before the paste (not VOID
 * or DELETED) updates that claim instead: the newest such DRAFT is edited to the line's amount (when it differs)
 * and opened; a line whose matches include no DRAFT is refused. It is one change: any refusal (of a line, or one
 * the open button would give) refuses the whole paste, writing nothing to the store or the audit file.
 */
public class PasteClaims {
    /** A line to go through: its claim's fields, and the DRAFT it updates (null to add a claim). */
    private record Planned(int number, Person person, ClaimFields fields, Claim draft) {
    }

    /** Carries a refusal out of the nested transaction (which rolls back on it). */
    private static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final InvalidSheetRequestException cause;

        Refused(InvalidSheetRequestException cause) {
            super(cause.getMessage(), cause, false, false);
            this.cause = cause;
        }
    }

    public void paste(@PathVariable("sheetId") String sheetId, @Val PasteLines lines, PersonStore people,
            ClaimStore claims, PeriodStore periods, SheetStore sheets,
            net.officefloor.hq.app.settings.SettingsStore settings, ClaimLockStore locks,
            PlatformTransactionManager transactions,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<PasteResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        LocalDate today = settings.claimDate(sheet); // the entry date while set, else the sheet's today

        List<Planned> planned = new ArrayList<>();
        Set<String> refs = new HashSet<>();
        Map<Long, List<Claim>> before = new HashMap<>(); // each person's claims as they stood before the paste
        Set<Long> taken = new HashSet<>(); // the DRAFTs an earlier line of the paste updates
        for (PasteLine line : lines.lines()) {
            try {
                Person person = people.findByName(sheet, line.name());
                if (person == null) {
                    throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
                }
                ClaimFields dated = line.claim().date() != null ? line.claim() : line.claim().dated(today);
                List<Claim> own = before.computeIfAbsent(person.id(), id -> claims.listOfPerson(sheet, id));
                Claim draft = null;
                boolean matched = false;
                for (Claim c : own) {
                    if (ClaimStatus.VOID.equals(c.status()) || ClaimStatus.DELETED.equals(c.status())
                            || !dated.date().toString().equals(c.date()) || !text(dated.note()).equals(text(c.note()))) {
                        continue;
                    }
                    matched = true;
                    if (ClaimStatus.DRAFT.equals(c.status()) && !taken.contains(c.id())
                            && (draft == null || c.listed() > draft.listed())) {
                        draft = c;
                    }
                }
                if (matched && draft == null) {
                    throw new InvalidSheetRequestException(
                            "It matches a claim of " + person.name() + " that is not a draft: only a draft can be updated.");
                }
                if (draft != null) {
                    taken.add(draft.id());
                    String holder = locks.holder(sheet, draft.id());
                    if (holder != null && !holder.equals(by)) {
                        throw new ClaimLockedException(holder);
                    }
                    periods.refuseIfClosed(sheet, LocalDate.parse(draft.dueBy()));
                    // the draft keeps its own fields: only its amount takes the line's
                    dated = new ClaimFields(dated.amount(), LocalDate.parse(draft.date()), draft.note(),
                            draft.corrects(), draft.ref(), draft.tags());
                } else {
                    periods.refuseIfClosed(sheet, claims.dueByFor(sheet, person.id(), dated.date()));
                    String ref = dated.ref();
                    if (ref != null) {
                        if (!refs.add(ref.toLowerCase(java.util.Locale.ROOT))) {
                            throw new InvalidSheetRequestException("The reference " + ref + " is repeated in the paste.");
                        }
                        claims.refuseUsedRef(sheet, null, ref);
                    }
                }
                people.refuseIfRetiredBefore(sheet, person.id(), dated.date());
                planned.add(new Planned(line.number(), person, dated, draft));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + line.number() + ": " + e.getMessage());
            }
        }

        // added and opened (or edited and opened) in paste order; a refusal rolls back all of it and its records
        TransactionTemplate nested = new TransactionTemplate(transactions);
        nested.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        List<Claim> done;
        try {
            done = audit.held(() -> nested.execute(status -> {
                List<Claim> opened = new ArrayList<>();
                for (Planned p : planned) {
                    try {
                        opened.add(goThrough(sheet, by, p, claims, periods, settings, locks, audit, rollup));
                    } catch (InvalidSheetRequestException e) {
                        throw new Refused(new InvalidSheetRequestException("Line " + p.number() + ": " + e.getMessage()));
                    }
                }
                return opened;
            }));
        } catch (Refused r) {
            throw r.cause;
        }
        response.send(new PasteResult(done.size(), done));
    }

    /** Add (or edit) one line's claim and open it as the open button would; its records, then the roll-up's. */
    private static Claim goThrough(String sheet, String by, Planned p, ClaimStore claims, PeriodStore periods,
            net.officefloor.hq.app.settings.SettingsStore settings, ClaimLockStore locks, Audit audit, Rollup rollup) throws InvalidSheetRequestException {
        String name = p.person().name();
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim claim;
        if (p.draft() == null) {
            claim = claims.add(sheet, p.person().id(), p.fields(), by);
            audit.record("CLAIM_ADDED sheet=" + sheet + " by=" + by + " person=" + name + " amount="
                    + claim.amount() + " date=" + claim.date() + (claim.ref() != null ? " ref=" + claim.ref() : ""));
            if (claim.lateEntry()) {
                audit.record("LATE_ENTRY sheet=" + sheet + " by=" + by + " person=" + name
                        + " amount=" + claim.amount() + " date=" + claim.date());
            }
        } else if (new java.math.BigDecimal(p.draft().amount()).compareTo(p.fields().amount()) != 0) {
            claim = claims.update(sheet, p.draft().id(), p.fields(), by);
            if (claim == null) {
                throw new ClaimNotDraftException();
            }
            if (!ClaimStatus.DRAFT.equals(claim.status())) {
                throw new ClaimNotDraftException();
            }
            locks.release(sheet, claim.id(), by);
            audit.record("CLAIM_EDITED sheet=" + sheet + " by=" + by + " person=" + name + " amount="
                    + claim.amount() + " date=" + claim.date()
                    + (claim.number() != null ? " number=" + claim.number() : ""));
        } else {
            claim = p.draft();
        }
        LocalDate dueBy = LocalDate.parse(claim.dueBy());
        periods.refuseIfClosed(sheet, dueBy);
        periods.refuseIfCapped(sheet, claim.personId(), dueBy);
        settings.refuseIfAtMaxOpen(sheet, claim.personId());
        ClaimStatus.Transition opening = ClaimStatus.opening();
        ClaimStore.Changed change = claims.changeStatus(sheet, claim.id(), opening, by);
        Claim opened = change.after();
        audit.record(change.made().event() + " sheet=" + sheet + " by=" + by + " person=" + name + " amount="
                + opened.amount() + " date=" + opened.date()
                + (opened.number() != null ? " number=" + opened.number() : ""));
        rollup.report(sheet, by, before);
        return claims.find(sheet, opened.id());
    }

    private static String text(String s) {
        return s == null ? "" : s;
    }
}
