package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/paste: lines of name,amount,date,note (the note may hold
 * a trailing " #<reference>" giving the claim's external reference, unique on the sheet and in the paste;
 * commas, the date may be blank for the entry date while set, else the sheet's today, the note may be absent).
 * Each line, in order, is opened by the signed-in user exactly as the open button would (numbered in paste
 * order, CLAIM_OPENED with its rollup lines):
 * <ul>
 * <li>a line whose person, date and note match one of that person's claims as they stood before the paste
 * (void and deleted claims never match; claims the paste adds never match) updates that claim: the newest
 * matching DRAFT is edited to the line's amount (CLAIM_EDITED when it changes) and opened; a line whose
 * matches hold no DRAFT is an error;</li>
 * <li>any other line adds a DRAFT claim (CLAIM_ADDED) which is then opened.</li>
 * </ul>
 * Every line is checked first with the claim form's rules; one failing line, or any refusal the open
 * would give, refuses the whole paste and nothing is written. Responds with the claims the lines went
 * through to, in paste order.
 */
public class PasteClaims {

    /** A checked line: its person, its input, and the DRAFT it updates (null when it adds a claim). */
    private record Line(int number, Person person, ClaimInput input, Claim draft) {
    }

    /** Carries a refusal out of the transaction callback, which may throw only unchecked exceptions. */
    private static final class Refused extends RuntimeException {
        private final InvalidClaimException cause;

        Refused(InvalidClaimException cause) {
            super(cause.getMessage(), cause, false, false);
            this.cause = cause;
        }
    }

    public void create(@PathVariable("sheetId") String sheetId, @RequestBody PasteRequest request,
            SheetStore sheets, ClaimStore store, PersonStore people, PeriodStore periods, Audit audit,
            Rollup rollup, SettingsStore roles, PlatformTransactionManager transactions,
            ObjectResponse<List<Claim>> response) throws InvalidClaimException {
        // The whole paste is one transaction of its own: a refusal on any line rolls back every line before it,
        // and the audit lines are written only once it commits.
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        List<Claim> done;
        try {
            done = tx.execute(status -> {
                try {
                    return paste(sheetId, request, sheets, store, people, periods, audit, rollup, roles);
                } catch (InvalidClaimException e) {
                    throw new Refused(e);
                }
            });
        } catch (Refused r) {
            throw r.cause;
        }
        response.send(done);
    }

    private static List<Claim> paste(String sheetId, PasteRequest request, SheetStore sheets, ClaimStore store,
            PersonStore people, PeriodStore periods, Audit audit, Rollup rollup, SettingsStore roles)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);

        List<Line> lines = new ArrayList<>();
        Set<String> refs = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            Line line = check(sheet, raw[i], i + 1, roles.claimDefaultDate(sheet, today), user, store, people, periods);
            String ref = line.input().ref();
            if (ref != null && !refs.add(ref.toLowerCase(Locale.ROOT)))
                throw new InvalidClaimException("Line " + (i + 1) + ": the reference " + ref + " is repeated in the paste.");
            lines.add(line);
        }
        if (lines.isEmpty()) throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");

        List<Claim> done = new ArrayList<>();
        for (Line line : lines) {
            try {
                long id = line.draft() == null ? add(sheet, today, line, store, periods, audit, rollup).id()
                        : edit(sheet, line, store, audit, rollup);
                done.add(ClaimStatusChanger.change(sheet, line.input().user(), "open", id, store, periods, roles,
                        audit, rollup));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.number() + ": " + e.getMessage());
            }
        }
        return done;
    }

    /** Add the line's claim as a DRAFT, as the claim form would; the claim as stored. */
    private static Claim add(String sheet, LocalDate today, Line line, ClaimStore store, PeriodStore periods,
            Audit audit, Rollup rollup) {
        ClaimInput in = line.input();
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim created = store.add(sheet, line.person().id(), in);
        store.log(sheet, created.id(), created.status(), in.user(), today, rollup.dueText(sheet, created));
        Claim saved = store.find(sheet, created.id());
        audit.change("CLAIM_ADDED", sheet, in.user(), saved.addedFields(line.person().name()));
        saved = LateEntry.record(periods, store, audit, sheet, in.user(), line.person().name(), saved);
        rollup.audit(sheet, in.user(), before);
        return saved;
    }

    /** Edit the matched DRAFT to the line's amount (and its reference when the line gives one), writing
     *  CLAIM_EDITED only when that changes it; the claim's id. */
    private static long edit(String sheet, Line line, ClaimStore store, Audit audit, Rollup rollup)
            throws InvalidClaimException {
        Claim was = line.draft();
        ClaimInput in = line.input();
        String ref = in.ref() != null ? in.ref() : was.ref();
        boolean sameRef = ref == null ? was.ref() == null : ref.equals(was.ref());
        if (in.cents() == cents(was.amount()) && sameRef) return was.id();
        String tags = was.tags() == null || was.tags().isEmpty() ? null : String.join(",", was.tags());
        ClaimInput edited = new ClaimInput(in.cents(), LocalDate.parse(was.date()), was.note() == null ? "" : was.note(),
                in.user(), was.corrects(), ref, tags);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim saved = store.update(sheet, was.id(), edited);
        if (saved == null) throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        audit.change("CLAIM_EDITED", sheet, in.user(), saved.auditFields(store.personName(sheet, saved.personId())));
        rollup.audit(sheet, in.user(), before);
        return was.id();
    }

    private static long cents(String amount) {
        return new BigDecimal(amount).movePointRight(2).longValueExact();
    }

    private static String noteOf(String note) {
        return note == null ? "" : note.trim();
    }

    private static Line check(String sheet, String line, int number, LocalDate today, String user,
            ClaimStore store, PersonStore people, PeriodStore periods) throws InvalidClaimException {
        String[] f = line.split(",", 4);
        String name = f[0].trim();
        String amount = f.length > 1 ? f[1] : "";
        String date = f.length > 2 ? f[2] : "";
        String note = f.length > 3 ? f[3].trim() : "";
        // a note ending " #<reference>" gives the claim's reference; that part is not the note
        String ref = null;
        int hash = note.lastIndexOf(" #");
        if (hash >= 0 && !note.substring(hash + 2).isBlank()) {
            ref = note.substring(hash + 2);
            note = note.substring(0, hash);
        }
        try {
            if (name.isEmpty()) throw new InvalidClaimException("Enter a name.");
            Person p = people.findByName(sheet, name);
            if (p == null) throw new InvalidClaimException(name + " is not on this sheet.");
            ClaimInput in = ClaimInput.of(new ClaimRequest(amount, date, note, user, null, ref, null), today);
            // the person's claims as they stand before the paste, newest first: the line's date and note
            // matching any (void and deleted aside) updates the newest such DRAFT instead of adding one
            String day = in.date().toString();
            boolean matched = false;
            Claim draft = null;
            for (Claim c : store.listOf(sheet, p.id())) {
                if ("VOID".equals(c.status()) || "DELETED".equals(c.status())) continue;
                if (!day.equals(c.date()) || !noteOf(c.note()).equals(in.note())) continue;
                matched = true;
                if ("DRAFT".equals(c.status())) {
                    draft = store.find(sheet, c.id());
                    break;
                }
            }
            if (matched && draft == null)
                throw new InvalidClaimException(p.name() + " already has a claim on " + day
                        + " with that note that is not a draft.");
            if (draft == null) {
                ClaimGuard.notClosed(periods, sheet, store.dueByFor(sheet, p.id(), in.date()));
                ClaimGuard.notAfterRetirement(people, sheet, p.id(), in.date());
                ClaimGuard.corrects(store, sheet, p.id(), in);
                ClaimGuard.refFree(store, sheet, in, null);
            } else {
                ClaimGuard.notLockedByOther(draft, user);
                ClaimGuard.notClosed(periods, sheet, draft);
                if (!draft.lines().isEmpty() && in.cents() != ClaimLines.total(draft.lines()))
                    throw new InvalidClaimException("This claim's amount is the total of its lines (" + draft.amount()
                            + "); add a line instead.");
                ClaimGuard.corrects(store, sheet, p.id(), in, draft.id());
                ClaimGuard.refFree(store, sheet, in, draft.id());
            }
            return new Line(number, p, in, draft);
        } catch (InvalidClaimException e) {
            throw new InvalidClaimException("Line " + number + ": " + e.getMessage());
        }
    }
}
