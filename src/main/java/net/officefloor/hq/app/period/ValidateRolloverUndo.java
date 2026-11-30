package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an undo of the sheet's last rollover before anything is written: a signed-in steward on a loaded
 * sheet, a last rollover not yet undone, made by the same user on the sheet's today, and no claim (of any
 * status) belonging to one of the periods it generated.
 */
public class ValidateRolloverUndo {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RolloverUndoRequest request,
            SettingRepository settings, PeriodRepository periods, RolloverRepository rollovers,
            ClaimRepository claims, Out<ValidRolloverUndo> out) throws InvalidPeriodException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !periods.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPeriodException("Only a steward can undo a rollover.");
        }
        RolloverRecord last = rollovers.last(id).orElse(null);
        if (last == null || last.undone()) {
            throw new InvalidPeriodException("There is no rollover to undo.");
        }
        if (!last.madeBy().equals(by)) {
            throw new InvalidPeriodException("Only " + last.madeBy() + ", who made the last rollover, can undo it.");
        }
        if (!last.madeOn().equals(claims.today(id))) {
            throw new InvalidPeriodException("The last rollover can only be undone on the day it was made ("
                    + last.madeOn() + ").");
        }
        List<Period> generated = periods.list(id).stream().filter(p -> last.periodIds().contains(p.id())).toList();
        for (Claim claim : claims.list(id)) {
            for (Period p : generated) {
                if (within(claim.date(), p) || within(claim.dueBy(), p)) {
                    throw new InvalidPeriodException("A claim belongs to period " + p.name()
                            + ", which the rollover made: it cannot be undone.");
                }
            }
        }
        out.set(new ValidRolloverUndo(by, last));
    }

    private static boolean within(java.time.LocalDate date, Period p) {
        return date != null && !date.isBefore(p.from()) && !date.isAfter(p.to());
    }
}
