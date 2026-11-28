package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a holiday to the sheet. A claim created afterwards skips it (with weekends) when its terms are
 * counted in business days. Every claim not SETTLED or VOID whose due-by is on or after the holiday is
 * re-fixed: the terms it was fixed with (its business days from its date to its due-by over the holidays
 * before this one) counted again from its date over the holidays now on the sheet; a due-by a steward
 * set directly stays as set. HOLIDAY_ADDED is
 * followed by the rollup lines of any figures that moved. A date already on the list is refused.
 */
public class AddHoliday {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody HolidayRequest request,
            SheetRepository sheets, SettingRepository settings, HolidayRepository holidays,
            net.officefloor.hq.app.claim.ClaimRepository claims, net.officefloor.hq.app.Rollup rollup, Audit audit,
            ObjectResponse<HolidaysResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String text = request.date() == null ? "" : request.date().trim();
        LocalDate date;
        try {
            if (!text.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException(text, text, 0);
            date = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the holiday as yyyy-mm-dd.");
        }
        if (holidays.has(id, date)) throw new InvalidSheetException("That date is already a holiday.");
        net.officefloor.hq.app.Rollup.Snapshot before = rollup.snapshot(id);
        java.util.Set<LocalDate> was = holidays.all(id);
        holidays.add(id, date);
        java.util.Set<LocalDate> now = new java.util.HashSet<>(was);
        now.add(date);
        for (net.officefloor.hq.app.claim.ClaimResponse c : claims.list(id)) {
            if (c.dueBy() == null || "SETTLED".equals(c.status()) || "VOID".equals(c.status())) continue;
            LocalDate dueBy = LocalDate.parse(c.dueBy());
            if (dueBy.isBefore(date)) continue;
            if (claims.dueBySet(id, c.id())) continue; // a due-by a steward set stays as set
            LocalDate claimDate = LocalDate.parse(c.date());
            int terms = HolidayRepository.businessDaysBetween(was, claimDate, dueBy);
            LocalDate refixed = HolidayRepository.businessDaysAfter(now, claimDate, terms);
            if (!refixed.equals(dueBy)) claims.setDueBy(id, c.id(), refixed);
        }
        audit.record("HOLIDAY_ADDED sheet=" + id + " by=" + by + " date=" + date);
        rollup.report(id, by, before);
        response.send(new HolidaysResponse(holidays.list(id)));
    }
}
