package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Snapshots each person's due-total when today moves, stores the sheet's new today (creating the sheet when never loaded), then, while grace days are on, closes every
 * open period whose to-date plus the grace days is before the new today, in to-date order, as a close by hand would;
 * audits the rollups it moved and publishes the sheet.
 */
public class ApplyToday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val LocalDate today,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidTodayException {
        String id = SheetIds.valid(sheetId);
        if (!repository.allowed(id, "today", user)) {
            throw new InvalidTodayException("Your role may not change the sheet's today");
        }
        Sheet before = repository.find(id);
        repository.ensure(id);
        repository.lockSheet(id);
        LocalDate leaving = repository.today(id);
        if (!today.equals(leaving)) {
            // each person's due-total as it stood on the day being left, before the change takes effect
            // while the score log is on, each person's score as it stood on the day being left, before the snapshots
            if (before != null && before.scoreLog()) {
                audit.score(id, user, before);
            }
            audit.snapshot(id, user, before);
            // a change of today ends every open editor's lock on the sheet's claims
            repository.unlockClaims(id);
        }
        repository.setToday(id, today);
        if (!today.equals(leaving) && before != null) {
            // stored once the new today is set: the snapshot is taken on leaving the day, so the as-of view of the
            // day left does not show it yet
            repository.addSnapshots(id, leaving, before);
        }
        Integer grace = repository.graceDays(id);
        if (grace != null) {
            List<SheetRepository.StoredPeriod> due = repository.periods(id).stream()
                    .filter(p -> !p.closed() && p.to().plusDays(grace).isBefore(today))
                    .sorted(Comparator.comparing(SheetRepository.StoredPeriod::to)).toList();
            for (SheetRepository.StoredPeriod stored : due) {
                Sheet current = repository.find(id);
                Period period = current.periods().stream().filter(p -> p.name().equals(stored.name())).findFirst()
                        .orElseThrow();
                repository.closePeriod(id, period.name(), new BigDecimal(period.dueTotal()), current.people());
                audit.periodAutoClosed(id, user, period.name(), period.dueTotal());
            }
        }
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
