package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Undoes the sheet's last rollover (the steward who made it, on the sheet-today it was made): removes the periods it
 * generated and takes back the openings it added, then writes ROLLOVER_UNDONE. Refused when there is no rollover to
 * undo, when the sheet's today has moved on, when another user asks, or when a claim now belongs to one of the
 * periods it generated.
 */
public class ApplyRolloverUndo {
    public void apply(@PathVariable("sheetId") String sheetId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePeriodsResult> result) throws InvalidSheetIdException, InvalidPeriodException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new InvalidPeriodException("Only a steward may undo a rollover");
        }
        SheetRepository.LastRollover last = repository.lastRollover(id);
        if (last == null) {
            throw new InvalidPeriodException("There is no rollover to undo");
        }
        if (!last.by().equals(by)) {
            throw new InvalidPeriodException("Only " + last.by() + ", who made the rollover, may undo it");
        }
        if (!last.on().equals(repository.today(id))) {
            throw new InvalidPeriodException("A rollover can only be undone on the day it was made");
        }
        Set<String> made = new HashSet<>(last.periods());
        Sheet sheet = repository.find(id);
        for (Person person : sheet.people()) {
            for (Claim c : person.claims()) {
                if (c.period() != null && made.contains(c.period())) {
                    throw new InvalidPeriodException("A claim belongs to period " + c.period()
                            + " made by the rollover");
                }
            }
        }
        for (Map.Entry<String, Map<Long, BigDecimal>> p : last.openings().entrySet()) {
            for (Map.Entry<Long, BigDecimal> e : p.getValue().entrySet()) {
                repository.takeOpening(id, e.getKey(), p.getKey(), e.getValue());
            }
        }
        for (String name : last.periods()) {
            repository.removePeriod(id, name);
        }
        repository.clearLastRollover(id);
        audit.rolloverUndone(id, user, last.fy());
        result.set(new GeneratePeriodsResult(repository.find(id), last.periods().size()));
    }
}
