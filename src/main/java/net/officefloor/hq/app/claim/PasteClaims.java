package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/paste: lines of name,amount,date,note (the note may hold
 * a trailing " #<reference>" giving the claim's external reference, unique on the sheet and in the paste;
 * commas, the date may be blank for the entry date while set, else the sheet's today, the note may be absent) each add a DRAFT
 * claim, in order, to the named person on the sheet. Every line is checked first with the claim
 * form's rules; one failing line refuses the whole paste and nothing is written. Responds with the
 * added claims, in the order added.
 */
public class PasteClaims {

    private record Line(Person person, ClaimInput input) {
    }

    public void create(@PathVariable("sheetId") String sheetId, @RequestBody PasteRequest request,
            SheetStore sheets, ClaimStore store, PersonStore people, PeriodStore periods, Audit audit,
            Rollup rollup, SettingsStore roles, ObjectResponse<List<Claim>> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        String text = request == null || request.text() == null ? "" : request.text();
        String user = request == null || request.user() == null ? "" : request.user();
        if (roles.viewer(sheet, user.trim())) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);

        List<Line> lines = new ArrayList<>();
        java.util.Set<String> refs = new java.util.HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r");
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            Line line = check(sheet, raw[i], i + 1, roles.claimDefaultDate(sheet, today), user, store, people, periods);
            String ref = line.input().ref();
            if (ref != null && !refs.add(ref.toLowerCase(java.util.Locale.ROOT)))
                throw new InvalidClaimException("Line " + (i + 1) + ": the reference " + ref + " is repeated in the paste.");
            lines.add(line);
        }
        if (lines.isEmpty()) throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");

        List<Claim> added = new ArrayList<>();
        for (Line line : lines) {
            ClaimInput in = line.input();
            long person = line.person().id();
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Claim created = store.add(sheet, person, in);
            store.log(sheet, created.id(), created.status(), in.user(), today, rollup.dueText(sheet, created));
            Claim saved = store.find(sheet, created.id());
            audit.change("CLAIM_ADDED", sheet, in.user(), saved.addedFields(line.person().name()));
            saved = LateEntry.record(periods, store, audit, sheet, in.user(), line.person().name(), saved);
            rollup.audit(sheet, in.user(), before);
            added.add(saved);
        }
        response.send(added);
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
            ClaimGuard.notClosed(periods, sheet, store.dueByFor(sheet, p.id(), in.date()));
            ClaimGuard.notAfterRetirement(people, sheet, p.id(), in.date());
            ClaimGuard.corrects(store, sheet, p.id(), in);
            ClaimGuard.refFree(store, sheet, in, null);
            return new Line(p, in);
        } catch (InvalidClaimException e) {
            throw new InvalidClaimException("Line " + number + ": " + e.getMessage());
        }
    }
}
