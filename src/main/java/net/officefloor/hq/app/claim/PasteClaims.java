package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Paste claims, one per line as name,amount,date,note (the note may hold commas; a blank date is
 * the entry date while set, else the sheet's today; the note may be absent). Every line is checked with the claim form's rules before
 * anything is written: one failing line refuses the whole paste and writes nothing. A note ending in
 * " #<reference>" gives the claim that external reference (not part of the note), checked as the claim
 * form's is; a reference repeated within the paste refuses it too.
 *
 * Each line then goes through OPEN, in paste order: a line naming a person, date and note that match one of
 * the person's claims as they stood before the paste (never one the paste adds, never a VOID or DELETED one)
 * updates the newest such DRAFT to its amount (CLAIM_EDITED when it changes) instead of adding one (a line whose
 * matches hold no DRAFT is refused); any other line adds a claim. Each is then opened by the signed-in user
 * exactly as the open button would; a refused open refuses the whole paste, which writes nothing (the
 * transaction rolls back and the held audit records are dropped).
 */
public class PasteClaims {

    private record Line(PersonResponse person, BigDecimal amount, LocalDate date, String note, String ref) {
    }

    public void paste(@PathVariable("sheetId") String sheetId, @RequestBody PasteRequest request,
            SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, PersonRepository people,
            Audit audit, Rollup rollup, net.officefloor.hq.app.setting.SettingRepository settings,
            net.officefloor.hq.app.person.WatchRepository watches,
            org.springframework.transaction.PlatformTransactionManager transactions, ObjectResponse<PasteResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate entryDate = settings.entryDate(id, today);
        String text = request == null || request.text() == null ? "" : request.text();

        // The claims as they stood before the paste, newest first.
        List<ClaimResponse> before = claims.list(id);
        List<Line> lines = new ArrayList<>();
        List<ClaimResponse> targets = new ArrayList<>();
        List<Integer> lineNumbers = new ArrayList<>();
        java.util.Set<String> refs = new java.util.HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                Line line = check(id, raw[i], entryDate, claims, periods, people);
                if (line.ref() != null && !refs.add(line.ref().toLowerCase(java.util.Locale.ROOT)))
                    throw new InvalidSheetException("The reference " + line.ref() + " is given twice in the paste.");
                ClaimResponse target = match(line, before);
                if (target != null) {
                    BigDecimal linesTotal = claims.linesTotal(id, target.id());
                    if (linesTotal != null && line.amount().compareTo(linesTotal) != 0)
                        throw new InvalidSheetException("The matching claim has lines: its amount is their total, "
                                + linesTotal.toPlainString() + ".");
                    if (target.lockedBy() != null && !target.lockedBy().equals(by))
                        throw new InvalidSheetException("The matching claim is being edited by " + target.lockedBy() + ".");
                    if (line.ref() != null) ClaimFields.ref(line.ref(), id, target.id(), claims);
                }
                lines.add(line);
                targets.add(target);
                lineNumbers.add(i + 1);
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of name,amount,date,note.");

        // All or nothing: the lines run under a savepoint rolled back on any refusal, and their audit
        // records are held back until every line went through.
        org.springframework.transaction.TransactionStatus tx = transactions.getTransaction(
                new org.springframework.transaction.support.DefaultTransactionDefinition(
                        org.springframework.transaction.TransactionDefinition.PROPAGATION_NESTED));
        audit.hold();
        try {
            for (int i = 0; i < lines.size(); i++) {
                try {
                    long claimId = targets.get(i) == null ? add(id, by, today, lines.get(i), claims, periods, audit, rollup)
                            : edit(id, by, lines.get(i), targets.get(i), claims, audit, rollup);
                    ChangeClaimStatus.apply(id, by, claimId, "open", claims, periods, settings, audit, rollup, watches);
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + lineNumbers.get(i) + ": " + e.getMessage());
                }
            }
        } catch (InvalidSheetException | RuntimeException e) {
            transactions.rollback(tx);
            audit.discard();
            throw e;
        }
        transactions.commit(tx);
        audit.release();
        response.send(new PasteResponse(lines.size()));
    }

    /**
     * The claim a line updates: the newest DRAFT of the line's person with its date and note among the claims
     * before the paste; null when none matches; refused when the matches hold no DRAFT.
     */
    private static ClaimResponse match(Line line, List<ClaimResponse> before) throws InvalidSheetException {
        boolean matched = false;
        for (ClaimResponse c : before) {
            if (c.personId() != line.person().id()) continue;
            if ("VOID".equals(c.status()) || "DELETED".equals(c.status())) continue;
            if (!line.date().toString().equals(c.date())) continue;
            if (!line.note().equals(c.note() == null ? "" : c.note().trim())) continue;
            if ("DRAFT".equals(c.status())) return c;
            matched = true;
        }
        if (matched)
            throw new InvalidSheetException("A claim of " + line.person().name() + " with that date and note is no longer a draft.");
        return null;
    }

    /** Add the line as a DRAFT claim, as the paste always has; returns its id. */
    private static long add(String id, String by, LocalDate today, Line line, ClaimRepository claims,
            PeriodRepository periods, Audit audit, Rollup rollup) {
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        long claimId = claims.add(id, line.person().id(), line.amount(), line.date(), line.note(), null, line.ref());
        audit.record("CLAIM_ADDED sheet=" + id + " by=" + by + " person=" + line.person().name()
                + " amount=" + line.amount().toPlainString() + " date=" + line.date() + ClaimFields.refAudit(line.ref()));
        if (periods.softClosedOn(id, ClaimRepository.dueByOf(claims.find(id, claimId)))) {
            claims.markLateEntry(id, claimId);
            audit.record("LATE_ENTRY sheet=" + id + " by=" + by + " person=" + line.person().name()
                    + " amount=" + line.amount().toPlainString() + " date=" + line.date());
        }
        rollup.report(id, by, figuresBefore);
        claims.log(id, claimId, "DRAFT", by, today, rollup.dueText(id, claimId));
        return claimId;
    }

    /** Edit the matching DRAFT to the line's amount (CLAIM_EDITED when it changes); returns its id. */
    private static long edit(String id, String by, Line line, ClaimResponse target, ClaimRepository claims,
            Audit audit, Rollup rollup) throws InvalidSheetException {
        if (line.ref() != null) claims.setRef(id, target.id(), line.ref());
        if (new BigDecimal(target.amount()).compareTo(line.amount()) == 0) return target.id();
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.updateDraft(id, target.id(), line.amount(), line.date(), target.note(), target.corrects()))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        claims.setEditedBy(id, target.id(), by);
        audit.record("CLAIM_EDITED sheet=" + id + " by=" + by + " person=" + line.person().name()
                + " amount=" + line.amount().toPlainString() + " date=" + line.date());
        rollup.report(id, by, figuresBefore);
        return target.id();
    }

    private static Line check(String sheetId, String line, LocalDate entryDate, ClaimRepository claims,
            PeriodRepository periods, PersonRepository people) throws InvalidSheetException {
        String[] f = line.split(",", 4);
        if (f.length < 2) throw new InvalidSheetException("Write the line as name,amount,date,note.");
        String name = f[0].trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a name.");
        PersonResponse person = people.findByName(sheetId, name);
        if (person == null) throw new InvalidSheetException(name + " is not on the sheet.");
        String rawNote = f.length > 3 ? f[3].trim() : "";
        String rawRef = null;
        int hash = rawNote.lastIndexOf(" #");
        if (hash >= 0) {
            rawRef = rawNote.substring(hash + 2);
            rawNote = rawNote.substring(0, hash);
        }
        ClaimRequest request = new ClaimRequest(null, person.id(), f[1], f.length > 2 ? f[2] : "",
                rawNote, null);
        BigDecimal amount = ClaimFields.amount(request);
        LocalDate date = ClaimFields.date(request, entryDate);
        String note = ClaimFields.note(request);
        ClaimFields.corrects(request, amount, sheetId, person.id(), claims);
        periods.requireOpen(sheetId, claims.dueByFor(sheetId, person.id(), date));
        people.requireNotRetiredOn(sheetId, person.id(), date);
        String ref = ClaimFields.ref(rawRef, sheetId, null, claims);
        return new Line(person, amount, date, note, ref);
    }
}
