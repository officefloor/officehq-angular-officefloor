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
            Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        String user = request.user().trim();
        Rollup.Snapshot before = rollup.take(id);
        // a change of today releases every claim editor's lock on the sheet
        if (!repository.today(id).map(today::equals).orElse(false)) {
            claims.unlockAll(id);
        }
        if (!repository.setToday(id, today)) {
            throw new SheetNotFoundException(id);
        }
        AutoClosePeriods.closeDue(id, today, user, repository, periods, people, claims, rates, settings, audit);
        rollup.record(id, user, before);
        sheet.set(new SheetResponse(id, today.toString(), repository.archived(id)));
    }
}
