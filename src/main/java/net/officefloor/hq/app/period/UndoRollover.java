package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Undo the sheet's last rollover: only by the steward who made it, on the same sheet-today, while it is
 *  not already undone and no claim (of any status) belongs to a period it generated. The periods it
 *  generated are removed and the opening balances it set are taken back; ROLLOVER_UNDONE fy=&lt;old FY&gt;
 *  is written. Anything refused writes nothing. */
public class UndoRollover {

    public void undo(@Val Sheet sheet, RolloverRepository rollovers, PeriodRepository periods,
            ClaimRepository claims, SheetRoleRepository roles, Audit audit, HttpServletRequest http)
            throws InvalidPeriodException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new InvalidPeriodException("Only a steward can undo a rollover.");
        }
        periods.lockSheet(sheet.getId());
        Rollover last = rollovers.findFirstBySheetIdOrderByIdDesc(sheet.getId()).orElse(null);
        if (last == null || last.isUndone()) {
            throw new InvalidPeriodException("There is no rollover to undo.");
        }
        if (!user.equals(last.getMadeBy())) {
            throw new InvalidPeriodException("Only the steward who made the rollover can undo it.");
        }
        if (!last.getMadeOn().equals(sheet.getToday())) {
            throw new InvalidPeriodException("A rollover can only be undone on the day it was made.");
        }
        Set<Long> made = new HashSet<>(last.getPeriodIds());
        List<Period> generated = periods.findBySheetIdOrderByFromAsc(sheet.getId()).stream()
                .filter(p -> made.contains(p.getId())).toList();
        for (Claim c : claims.findBySheetIdOrderByIdDesc(sheet.getId())) {
            LocalDate date = c.getDate();
            LocalDate dueBy = ClaimResponse.dueBy(c, sheet);
            for (Period p : generated) {
                if (p.contains(date) || p.contains(dueBy)) {
                    throw new InvalidPeriodException("A claim belongs to period " + p.getName()
                            + ": the rollover cannot be undone.");
                }
            }
        }
        for (Rollover.Opening o : last.getOpenings()) {
            if (made.contains(o.getPeriodId())) {
                continue; // the period goes, its opening with it
            }
            periods.findById(o.getPeriodId()).ifPresent(p -> {
                p.takeBackOpening(o.getPersonId(), o.getAmount());
                periods.save(p);
            });
        }
        periods.deleteAll(generated);
        last.markUndone();
        rollovers.save(last);
        periods.flush();
        audit.change("ROLLOVER_UNDONE", sheet.getId(), user, "fy=" + last.getFy());
    }
}
