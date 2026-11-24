package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimStatus;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Put the holiday on the sheet's list; a date already on it is refused. Every claim that is not SETTLED or
 *  VOID and whose due-by is on or after the new holiday has its due-by worked out again from its date, with
 *  the terms it was fixed with, over the holidays now on the sheet; a due-by a steward set directly stays as set. */
public class ApplyHoliday {

    private record Refix(Claim claim, int terms) {
    }

    public void apply(@Val Holiday holiday, @Val Sheet sheet, SheetRepository sheets, ClaimRepository claims)
            throws InvalidSettingException {
        LocalDate date = holiday.date();
        if (sheet.isHoliday(date)) {
            throw new InvalidSettingException(date + " is already a holiday.");
        }
        // the terms are recovered (when not recorded) over the holidays as they were before this one
        List<Refix> refixes = new ArrayList<>();
        for (Claim claim : claims.findBySheetIdOrderByIdDesc(sheet.getId())) {
            ClaimStatus status = claim.getStatus();
            LocalDate dueBy = claim.getDueBy();
            if (dueBy == null || claim.isDueBySet() || status == ClaimStatus.SETTLED || status == ClaimStatus.VOID || status == ClaimStatus.DELETED || dueBy.isBefore(date)) {
                continue;
            }
            int terms = claim.getDueTerms() != null ? claim.getDueTerms() : businessDaysBetween(sheet, claim.getDate(), dueBy);
            refixes.add(new Refix(claim, terms));
        }
        sheet.addHoliday(date);
        for (Refix refix : refixes) {
            Claim claim = refix.claim();
            claim.setDueTerms(refix.terms());
            claim.setDueBy(sheet.businessDaysAfter(claim.getDate(), refix.terms()));
            claims.save(claim);
        }
        sheets.saveAndFlush(sheet); // a date added at once by another user fails here, before anything is audited
        claims.flush();
    }

    /** The business days on the sheet after {@code from} up to and including {@code to}. */
    private static int businessDaysBetween(Sheet sheet, LocalDate from, LocalDate to) {
        int days = 0;
        for (LocalDate d = from.plusDays(1); !d.isAfter(to); d = d.plusDays(1)) {
            if (sheet.isBusinessDay(d)) {
                days++;
            }
        }
        return days;
    }
}
