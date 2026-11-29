package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.period.PeriodResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The cut history: for every period (earliest first) whose to-date is on or before the sheet's today (the
 * as-of date, when given), the pools, their members, the pot and the people's holds as they stood at the
 * end of its to-date. A closed or soft-closed period instead has them fixed when it was closed (whether or
 * not its to-date had come), until it is reopened: as they then stood at the end of its to-date when that
 * had passed, else as they stood at the close ({@link PeriodRepository#fixCuts}).
 */
public class ListCutHistory {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            SheetRepository sheets, PeriodRepository periods, ObjectResponse<List<CutHistoryResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        LocalDate asOf = AsOf.parse(asof);
        LocalDate today = asOf != null ? asOf : sheets.today(id);
        List<CutHistoryResponse> out = new ArrayList<>();
        if (today == null) {
            response.send(out);
            return;
        }
        List<PeriodResponse> list = AsOf.read(history, id, asof, () -> periods.list(id),
                jdbc -> new PeriodRepository(jdbc).list(id));
        Map<String, CutHistoryResponse> fixed = AsOf.read(history, id, asof, () -> periods.fixedCuts(id),
                jdbc -> new PeriodRepository(jdbc).fixedCuts(id));
        for (PeriodResponse p : list) {
            CutHistoryResponse cut = (p.closed() || p.soft()) ? fixed.get(p.name()) : null;
            if (cut != null) {
                // Closed or soft-closed: the cuts as they stood when it was closed, whatever its to-date.
                out.add(new CutHistoryResponse(p.name(), p.to(), cut.pot(), cut.pools(), cut.people()));
                continue;
            }
            LocalDate to;
            try {
                to = LocalDate.parse(p.to());
            } catch (RuntimeException e) {
                continue;
            }
            if (to.isAfter(today)) continue;
            out.add(history.asOf(id, to, jdbc -> {
                List<CutHistoryResponse.Person> people = new PersonRepository(jdbc).list(id).stream()
                        .map(r -> new CutHistoryResponse.Person(r.id(), r.name(), r.retiredFrom(),
                                r.holds() == null ? List.of() : r.holds()))
                        .toList();
                return new CutHistoryResponse(p.name(), p.to(), new SettingRepository(jdbc).potSet(id),
                        new PoolRepository(jdbc).list(id), people);
            }));
        }
        response.send(out);
    }
}
