package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * GET /api/sheets/{sheetId}/pool-history: for every period whose to-date is on or before the sheet's today (by
 * from-date), the pools as they stood at the end of that to-date — or, for a closed (or soft-closed) period, as they
 * stood at the moment it closed, fixed then.
 */
public class ListPoolHistory {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            SheetStore sheets, PeriodStore periods, PoolStore pools, PersonStore people, SettingsStore settings, PoolSnapshots snapshots,
            ObjectResponse<List<PoolHistory>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        LocalDate shown = AsOfHistory.parse(asOf);
        LocalDate previewed = shown == null ? AsOfHistory.parsePreview(preview) : null;
        LocalDate today = shown != null ? shown : previewed != null ? previewed : sheets.today(sheet);
        List<Period> list = history.read(sheet, asOf, preview, () -> periods.list(sheet));
        java.util.Map<String, PoolHistory> fixed = history.read(sheet, asOf, preview, () -> snapshots.fixed(sheet));
        List<PoolHistory> out = new ArrayList<>();
        for (Period p : list) {
            if (p.to() == null || p.to().compareTo(today.toString()) > 0) {
                continue;
            }
            PoolHistory atClose = p.closed() ? fixed.get(p.name()) : null;
            if (atClose != null) {
                out.add(new PoolHistory(p.name(), atClose.date(), atClose.pools(), atClose.pot(), atClose.people()));
                continue;
            }
            out.add(history.read(sheet, p.to(), () -> {
                java.math.BigDecimal pot = settings.pot(sheet);
                return new PoolHistory(p.name(), p.to(), pools.list(sheet),
                        pot == null ? null : pot.setScale(2).toPlainString(),
                        people.list(sheet).stream()
                                .map(x -> new PoolHistory.PersonState(x.id(), x.retiredFrom(), x.holds()))
                                .toList());
            }));
        }
        response.send(out);
    }
}
