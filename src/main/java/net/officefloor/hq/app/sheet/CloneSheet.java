package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimNumbers;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward clones the sheet to a never-used id (see {@link SheetCloner#copy}). Each claim that had a
 * number takes a fresh one by the clone's own numbering, in the order the originals were opened (the
 * sheet's today when each was first opened, then the order they were added to the clone). This sheet
 * audits SHEET_CLONE_MADE to=; the clone's first line is SHEET_CLONED from=, then a ROLLUP for every
 * person and its TOTALS. A refused clone writes nothing.
 */
public class CloneSheet {
    public void cloneTo(@PathVariable("sheetId") String sheetId, @RequestBody CloneRequest request,
            SheetRepository sheets, SheetCloner cloner, ClaimRepository claims, PersonRepository people,
            PeriodRepository periods, SettingRepository settings, Rollup rollup, Audit audit,
            ObjectResponse<CloneResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can clone the sheet.");
        String raw = request.to() == null ? "" : request.to().trim();
        if (raw.isEmpty()) throw new InvalidSheetException("Enter the sheet id to clone to.");
        String to = SheetIds.id(raw);
        if (to.equals(id) || cloner.used(to))
            throw new InvalidSheetException("Sheet " + to + " is already in use; clone to an empty sheet.");

        Map<Long, LocalDate> openedOn = cloner.firstOpenedOn(id);
        SheetCloner.Cloned cloned = cloner.copy(id, to, by);

        // Numbered claims are numbered afresh on the clone, in the order they were opened.
        Map<Long, ClaimResponse> originals = new HashMap<>();
        for (ClaimResponse c : claims.list(id)) originals.put(c.id(), c);
        List<Long> numbered = new ArrayList<>();
        Map<Long, Long> order = new HashMap<>();
        long place = 0;
        for (Map.Entry<Long, Long> e : cloned.claimIds().entrySet()) {
            order.put(e.getKey(), place++);
            ClaimResponse c = originals.get(e.getKey());
            if (c != null && c.number() != null) numbered.add(e.getKey());
        }
        numbered.sort(Comparator
                .comparing((Long c) -> openedOn.getOrDefault(c, LocalDate.parse(originals.get(c).date())))
                .thenComparingLong(order::get));
        Map<String, String> renumbered = new HashMap<>();
        for (Long c : numbered) {
            long newId = cloned.claimIds().get(c);
            String number = ClaimNumbers.numberFor(to, claims.find(to, newId), claims, periods, settings);
            claims.setNumber(to, newId, number);
            renumbered.put(originals.get(c).number(), number);
        }
        // A claim naming another by number (a correction, a split) names it by its new number.
        for (Map.Entry<Long, Long> e : cloned.claimIds().entrySet()) {
            ClaimResponse c = originals.get(e.getKey());
            if (c == null || (c.corrects() == null && c.splitFrom() == null)) continue;
            people.setClaimLinks(to, e.getValue(), renumbered.getOrDefault(c.corrects(), c.corrects()),
                    renumbered.getOrDefault(c.splitFrom(), c.splitFrom()));
        }

        audit.record("SHEET_CLONE_MADE sheet=" + id + " by=" + by + " to=" + to);
        audit.record("SHEET_CLONED sheet=" + to + " by=" + by + " from=" + id);
        Rollup.Snapshot now = rollup.snapshot(to);
        for (Rollup.Figures f : now.people().values())
            audit.record("ROLLUP sheet=" + to + " by=" + by + " person=" + f.name()
                    + " claimed=" + f.claimed().toPlainString()
                    + " due-total=" + (f.due() == null ? "n/a" : f.due().toPlainString())
                    + " overdue-total=" + f.overdue().toPlainString());
        audit.record("TOTALS sheet=" + to + " by=" + by
                + " claimed-total=" + now.claimedTotal().toPlainString()
                + " due-total=" + now.dueTotal().toPlainString()
                + " overdue-total=" + now.overdueTotal().toPlainString());
        response.send(new CloneResponse(id, to));
    }
}
