package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Paste lines of name,amount,date,note, in order, for the named person (who must be on the sheet, matched as names
 * are compared). The date may be blank (the entry date, else the sheet's today); the note may be absent and may hold
 * commas. Every line is checked first with the claim form's rules: if any fails, the paste is refused and nothing is
 * added. A line whose person, date and note match one of their claims as they stood before the paste (VOID and
 * DELETED claims never match) updates the newest such DRAFT to the line's amount (CLAIM_EDITED when it changes)
 * instead of adding a claim; a line whose matches include no DRAFT is refused. Each line's claim is then opened by the
 * user exactly as the open button would (numbered in paste order, with its rollup lines); any refusal an open would
 * give refuses the whole paste, writing nothing to the store or the audit file. Responds with the sheet and how many
 * lines went through.
 */
public class PasteClaims {
    private record Line(long personId, BigDecimal amount, LocalDate date, String note, String ref, Long match) {
    }

    /** Collects audit lines so a refused paste writes none; they go to the audit file once the paste went through. */
    private static final class PendingAudit extends Audit {
        private final List<String> lines = new ArrayList<>();

        PendingAudit() {
            super("", null);
        }

        @Override
        public synchronized void record(String entry) {
            lines.add(entry);
        }

        void flushTo(Audit audit) {
            for (String line : lines) {
                audit.record(line);
            }
        }
    }

    public void paste(@PathVariable("sheetId") String sheetId, @RequestBody PasteClaimsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            PlatformTransactionManager transactions, ObjectResponse<PasteClaimsResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.text() == null ? "" : request.text();
        store.ensure(id);
        synchronized (store) {
            LocalDate today = store.claimDefaultDate(id);
            List<Line> lines = new ArrayList<>();
            java.util.Set<String> refs = new java.util.HashSet<>();
            int n = 0;
            for (String raw : text.split("\\r?\\n", -1)) {
                n++;
                if (raw.isBlank()) {
                    continue;
                }
                try {
                    Line line = check(id, raw, today, store, user);
                    if (line.ref() != null && !refs.add(line.ref().toLowerCase(java.util.Locale.ROOT))) {
                        throw new InvalidSheetException("The reference " + line.ref() + " is given twice in this paste.");
                    }
                    lines.add(line);
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + n + ": " + e.getMessage());
                }
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of name,amount,date,note.");
            }
            String by = user == null ? null : user.trim();
            Permissions.check(id, "open", by, store, "Your role may not open a claim.");
            PendingAudit pending = new PendingAudit();
            // every line is written in one transaction: a refusal on any line rolls back the lines before it
            InvalidSheetException[] refused = new InvalidSheetException[1];
            new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                try {
                    write(id, user, by, lines, store, pending);
                } catch (InvalidSheetException e) {
                    refused[0] = e;
                    tx.setRollbackOnly();
                }
            });
            if (refused[0] != null) {
                throw refused[0];
            }
            pending.flushTo(audit);
            response.send(new PasteClaimsResponse(SheetResponse.of(id, store), lines.size()));
        }
    }

    /** Add (or update) and open each line's claim, recording to {@code audit}; a refusal throws mid-way. */
    private static void write(String id, String user, String by, List<Line> lines, SheetStore store, Audit pending)
            throws InvalidSheetException {
        for (Line l : lines) {
            Rollup before = Rollup.of(id, store);
            String person = store.personName(id, l.personId());
            long cid;
            if (l.match() != null) {
                cid = l.match();
                BigDecimal was = new BigDecimal(store.claimFacts(id, cid).amount());
                if (was.compareTo(l.amount()) != 0) {
                    if (!store.updateDraftClaim(id, cid, l.amount(), l.date(), l.note(), null, by)) {
                        throw new InvalidSheetException("Only a draft claim can be edited.");
                    }
                    pending.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_EDITED", id, user,
                            "person=" + person, "amount=" + l.amount().toPlainString(), "date=" + l.date()));
                }
                if (l.ref() != null) {
                    store.setClaimRef(id, cid, l.ref());
                }
            } else {
                if (!store.addClaim(id, l.personId(), l.amount(), l.date(), l.note(), null, by)) {
                    throw new InvalidSheetException("No such person on this sheet.");
                }
                cid = store.newestClaimId(id);
                if (l.ref() != null) {
                    store.setNewestClaimRef(id, l.ref());
                }
                pending.record(AuditLines.line("CLAIM_ADDED", id, user, "person=" + person,
                        "amount=" + l.amount().toPlainString(), "date=" + l.date(),
                        l.ref() == null ? null : "ref=" + l.ref()));
                Claims.lateEntry(id, user, store, pending, l.personId(), person, l.amount(), l.date());
            }
            ApplyClaimStatus.open(id, cid, user, store, pending);
            Rollup.record(before, id, user, store, pending);
        }
    }

    private static Line check(String id, String raw, LocalDate today, SheetStore store, String user)
            throws InvalidSheetException {
        String[] parts = raw.split(",", 4);
        if (parts.length < 2) {
            throw new InvalidSheetException("A line must be name,amount,date,note.");
        }
        String name = parts[0].strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A name is required.");
        }
        // the note may end with " #<reference>": that part is the claim's external reference, not its note
        String rawNote = parts.length > 3 ? parts[3].strip() : "";
        String rawRef = null;
        int hash = rawNote.lastIndexOf(" #");
        if (hash >= 0) {
            rawRef = rawNote.substring(hash + 2);
            rawNote = rawNote.substring(0, hash);
        }
        ClaimRequest claim = new ClaimRequest(parts[1], parts.length > 2 ? parts[2] : "", rawNote, "", rawRef, null);
        BigDecimal amount = Claims.amount(claim);
        String note = Claims.note(claim);
        Long pid = store.personIdByName(id, name);
        if (pid == null) {
            throw new InvalidSheetException(name + " is not on this sheet.");
        }
        LocalDate date = Claims.date(claim, today);
        store.checkOpenPeriod(id, store.dueByFor(id, pid, date));
        store.checkNotRetired(id, pid, date);
        Claims.corrects(claim, amount, id, pid, store);
        String ref = Claims.ref(claim);
        // a match among the person's claims as they stand before the paste: the newest DRAFT is updated
        List<SheetStore.ClaimMatch> matches = store.claimsMatching(id, pid, date, note);
        Long match = null;
        if (!matches.isEmpty()) {
            for (SheetStore.ClaimMatch m : matches) {
                if ("DRAFT".equals(m.status())) {
                    match = m.id();
                    break;
                }
            }
            if (match == null) {
                throw new InvalidSheetException(name + " already has a claim of " + date + " with this note that is not a draft.");
            }
            String lockedBy = store.claimLockedBy(id, match);
            if (lockedBy != null && !lockedBy.equals(user == null ? "" : user.trim())) {
                throw new InvalidSheetException("The claim is being edited by " + lockedBy + ".");
            }
            BigDecimal lineTotal = store.claimLineTotal(id, match);
            if (lineTotal != null && lineTotal.compareTo(amount) != 0) {
                throw new InvalidSheetException("The claim's amount is the sum of its lines ("
                        + lineTotal.toPlainString() + "); it cannot be typed.");
            }
        }
        Claims.checkRef(id, ref, match == null ? -1 : match, store);
        return new Line(pid, amount, date, note, ref, match);
    }
}
