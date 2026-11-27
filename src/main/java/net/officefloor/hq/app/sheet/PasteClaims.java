package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Paste lines of name,amount,date,note, adding a DRAFT claim per line, in order, for the named person (who must
 * be on the sheet, matched as names are compared). The date may be blank (the entry date, else the sheet's today); the note may be
 * absent and may hold commas. Every line is checked first with the claim form's rules: if any fails, the paste
 * is refused and nothing is added. Responds with the sheet and how many claims were added.
 */
public class PasteClaims {
    private record Line(long personId, BigDecimal amount, LocalDate date, String note) {
    }

    public void paste(@PathVariable("sheetId") String sheetId, @RequestBody PasteClaimsRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<PasteClaimsResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String text = request == null || request.text() == null ? "" : request.text();
        store.ensure(id);
        synchronized (store) {
            LocalDate today = store.claimDefaultDate(id);
            List<Line> lines = new ArrayList<>();
            int n = 0;
            for (String raw : text.split("\\r?\\n", -1)) {
                n++;
                if (raw.isBlank()) {
                    continue;
                }
                try {
                    lines.add(check(id, raw, today, store));
                } catch (InvalidSheetException e) {
                    throw new InvalidSheetException("Line " + n + ": " + e.getMessage());
                }
            }
            if (lines.isEmpty()) {
                throw new InvalidSheetException("Paste at least one line of name,amount,date,note.");
            }
            String by = user == null ? null : user.trim();
            for (Line l : lines) {
                Rollup before = Rollup.of(id, store);
                if (!store.addClaim(id, l.personId(), l.amount(), l.date(), l.note(), null, by)) {
                    throw new InvalidSheetException("No such person on this sheet.");
                }
                audit.record(AuditLines.line("CLAIM_ADDED", id, user, "person=" + store.personName(id, l.personId()),
                        "amount=" + l.amount().toPlainString(), "date=" + l.date()));
                Claims.lateEntry(id, user, store, audit, l.personId(), store.personName(id, l.personId()), l.amount(), l.date());
                Rollup.record(before, id, user, store, audit);
            }
            response.send(new PasteClaimsResponse(SheetResponse.of(id, store), lines.size()));
        }
    }

    private static Line check(String id, String raw, LocalDate today, SheetStore store)
            throws InvalidSheetException {
        String[] parts = raw.split(",", 4);
        if (parts.length < 2) {
            throw new InvalidSheetException("A line must be name,amount,date,note.");
        }
        String name = parts[0].strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A name is required.");
        }
        ClaimRequest claim = new ClaimRequest(parts[1], parts.length > 2 ? parts[2] : "",
                parts.length > 3 ? parts[3] : "", "");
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
        return new Line(pid, amount, date, note);
    }
}
