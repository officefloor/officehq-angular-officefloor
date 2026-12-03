package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.AutoClosePeriods;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Set the sheet's today; periods past their grace days close themselves, then the figures that moved are recorded. */
public class ApplySheetToday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val LocalDate today,
            @Val SheetTodayRequest request, SheetRepository repository, PeriodRepository periods, PersonRepository people,
            ClaimRepository claims, RateRepository rates, SettingsRepository settings, Audit audit, Rollup rollup,
            net.officefloor.hq.app.statement.SheetHistory history, net.officefloor.hq.app.asof.SheetSnapshots snapshots,
            Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        String user = request.user().trim();
        Rollup.Snapshot before = rollup.take(id);
        // a change of today releases every claim editor's lock on the sheet
        java.util.Optional<LocalDate> was = repository.today(id);
        if (!was.map(today::equals).orElse(false)) {
            claims.unlockAll(id);
            // every row the sheet holds is kept as the end of the today it leaves: the screen can be shown as of a
            // date from it (before the snapshot lines written on leaving that day)
            was.ifPresent(end -> snapshots.keep(id, end));
            // each person's due-total as it stood on the day being left, before any period closes
            if (was.isPresent()) {
                // while the score log is on, each person's score as it stood on the day being left comes first
                if (settings.scoreLog(id)) {
                    rollup.scores(id, user, before);
                }
                rollup.snapshot(id, user, was.get(), before);
            }
            // the sheet as it stands is the end of the today it leaves: a statement as of a date works from it
            was.ifPresent(end -> history.keep(id, end));
        }
        if (!repository.setToday(id, today)) {
            throw new SheetNotFoundException(id);
        }
        AutoClosePeriods.closeDue(id, today, user, repository, periods, people, claims, rates, settings, audit);
        rollup.record(id, user, before);
        sheet.set(new SheetResponse(id, today.toString(), repository.archived(id), repository.lastBatch(id)));
    }
}
