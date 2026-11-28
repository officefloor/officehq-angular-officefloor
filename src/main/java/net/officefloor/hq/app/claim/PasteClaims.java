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
 * Paste DRAFT claims, one per line as name,amount,date,note (the note may hold commas; a blank date is
 * the entry date while set, else the sheet's today; the note may be absent). Every line is checked with the claim form's rules before
 * anything is written: one failing line refuses the whole paste and writes nothing.
 */
public class PasteClaims {

    private record Line(PersonResponse person, BigDecimal amount, LocalDate date, String note) {
    }

    public void paste(@PathVariable("sheetId") String sheetId, @RequestBody PasteRequest request,
            SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, PersonRepository people,
            Audit audit, Rollup rollup, net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PasteResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate entryDate = settings.entryDate(id, today);
        String text = request == null || request.text() == null ? "" : request.text();

        List<Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            try {
                lines.add(check(id, raw[i], entryDate, claims, periods, people));
            } catch (InvalidSheetException e) {
                throw new InvalidSheetException("Line " + (i + 1) + ": " + e.getMessage());
            }
        }
        if (lines.isEmpty()) throw new InvalidSheetException("Paste at least one line of name,amount,date,note.");

        for (Line line : lines) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            long claimId = claims.add(id, line.person().id(), line.amount(), line.date(), line.note());
            audit.record("CLAIM_ADDED sheet=" + id + " by=" + by + " person=" + line.person().name()
                    + " amount=" + line.amount().toPlainString() + " date=" + line.date());
            if (periods.softClosedOn(id, ClaimRepository.dueByOf(claims.find(id, claimId)))) {
                claims.markLateEntry(id, claimId);
                audit.record("LATE_ENTRY sheet=" + id + " by=" + by + " person=" + line.person().name()
                        + " amount=" + line.amount().toPlainString() + " date=" + line.date());
            }
            rollup.report(id, by, figuresBefore);
            claims.log(id, claimId, "DRAFT", by, today, rollup.dueText(id, claimId));
        }
        response.send(new PasteResponse(lines.size()));
    }

    private static Line check(String sheetId, String line, LocalDate entryDate, ClaimRepository claims,
            PeriodRepository periods, PersonRepository people) throws InvalidSheetException {
        String[] f = line.split(",", 4);
        if (f.length < 2) throw new InvalidSheetException("Write the line as name,amount,date,note.");
        String name = f[0].trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a name.");
        PersonResponse person = people.findByName(sheetId, name);
        if (person == null) throw new InvalidSheetException(name + " is not on the sheet.");
        ClaimRequest request = new ClaimRequest(null, person.id(), f[1], f.length > 2 ? f[2] : "",
                f.length > 3 ? f[3] : "", null);
        BigDecimal amount = ClaimFields.amount(request);
        LocalDate date = ClaimFields.date(request, entryDate);
        String note = ClaimFields.note(request);
        ClaimFields.corrects(request, amount, sheetId, person.id(), claims);
        periods.requireOpen(sheetId, claims.dueByFor(sheetId, person.id(), date));
        people.requireNotRetiredOn(sheetId, person.id(), date);
        return new Line(person, amount, date, note);
    }
}
