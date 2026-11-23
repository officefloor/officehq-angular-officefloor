package net.officefloor.hq.app.period;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Undo the sheet's last rollover: the periods it generated are removed and the opening balances it set are taken back.
 * Only the steward who made it, on the same sheet-today it was made, and only while no claim (of any status) belongs
 * to a period it generated; refused otherwise, changing nothing.
 */
public class UndoRollover {
    public void undo(@PathVariable("sheetId") String sheetId, @RequestBody PeriodCloseRequest request,
            SettingsRepository settings, SheetRepository sheets, PeriodRepository periods, RolloverLogRepository log,
            ClaimRepository claims, Audit audit, Out<PeriodGenerated> out) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        Sheet sheet = id.isEmpty() ? null : sheets.find(id).orElse(null);
        if (sheet == null) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidPeriodException(SettingsRepository.ARCHIVED_REFUSED);
        }
        periods.lockSheet(id);
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidPeriodException("Only a steward can undo a rollover");
        }
        RolloverRecord last = log.last(id).filter(r -> !r.undone())
                .orElseThrow(() -> new InvalidPeriodException("There is no rollover to undo"));
        if (!last.madeBy().equals(user)) {
            throw new InvalidPeriodException("Only " + last.madeBy() + ", who made the rollover, can undo it");
        }
        if (!last.madeOn().equals(sheet.today())) {
            throw new InvalidPeriodException("A rollover can only be undone on the day it was made");
        }
        List<Period> generated = periods.list(id).stream().filter(p -> last.periods().contains(p.name())).toList();
        for (var c : claims.list(id)) {
            for (Period p : generated) {
                if (p.contains(c.periodDate())) {
                    throw new InvalidPeriodException("A claim now belongs to " + p.name() + ": the rollover cannot be undone");
                }
            }
        }
        for (RolloverRecord.Opening o : last.openings()) {
            if (!last.periods().contains(o.periodName())) {
                periods.takeBackOpening(id, o.periodName(), o.personId(), o.amount());
            }
        }
        for (Period p : generated) {
            periods.delete(id, p.name());
        }
        log.markUndone(last.id());
        audit.record("ROLLOVER_UNDONE sheet=" + id + " by=" + user + " fy=" + last.fy());
        out.set(new PeriodGenerated(generated.size(), List.of()));
    }
}
