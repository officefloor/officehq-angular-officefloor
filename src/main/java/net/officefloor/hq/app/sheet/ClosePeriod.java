package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Close a period of a sheet (open or soft-closed), fixing its due-total as it is now. An unknown or already closed period is
 * refused and nothing changes, as is a user whose role the permission matrix does not allow to close.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String period = name == null ? "" : name.strip();
        store.ensure(id);
        SheetResponse before = SheetResponse.of(id, store);
        PeriodResponse now = before.periods().stream()
                .filter(p -> p.name().equals(period)).findFirst().orElse(null);
        if (now == null) {
            throw new InvalidSheetException("No such period on this sheet.");
        }
        Permissions.check(id, "close", user, store, "Your role may not close a period.");
        if (now.closed()) {
            throw new InvalidSheetException("The period is already closed.");
        }
        if (!closeAt(before, now, user, store, audit, false)) {
            throw new InvalidSheetException("The period is already closed.");
        }
        sheet.set(SheetResponse.of(id, store));
    }

    /**
     * Close an open period of the sheet as {@code sheet} shows it now, fixing its due-total and each person's (due-total and carried figure), and
     * audit PERIOD_CLOSED (ending auto=yes for an automatic close). False when it was already closed.
     */
    static boolean closeAt(SheetResponse sheet, PeriodResponse period, String user, SheetStore store, Audit audit,
            boolean auto) {
        String id = sheet.id();
        if (period.soft()) {
            // a soft-closed period's figures are fixed afresh: work them out live
            String name = period.name();
            sheet = SheetResponse.of(id, store, name);
            period = sheet.periods().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
        }
        if (!store.closePeriod(id, period.name(), new BigDecimal(period.dueTotal()), figures(sheet, period.name()))) {
            return false;
        }
        store.fixPoolCuts(id, period.name(), sheet.pools());
        audit.record(auto
                ? AuditLines.line("PERIOD_CLOSED", id, user, "period=" + period.name(), "total=" + period.dueTotal(),
                        "auto=yes")
                : AuditLines.line("PERIOD_CLOSED", id, user, "period=" + period.name(), "total=" + period.dueTotal()));
        return true;
    }

    /**
     * Close, in order of their to-dates, every open period (neither closed nor soft-closed) whose to-date plus the sheet's grace days is before its
     * today (none when the grace days are off), each as a close by hand would at that moment.
     */
    static void autoClose(String id, String user, SheetStore store, Audit audit) {
        Integer grace = store.graceDays(id);
        if (grace == null) {
            return;
        }
        java.time.LocalDate today = store.today(id);
        java.util.List<String> due = store.periods(id).stream()
                .filter(p -> !p.fixed() && p.to().plusDays(grace).isBefore(today))
                .sorted(java.util.Comparator.comparing(Period::to))
                .map(Period::name).toList();
        for (String name : due) {
            SheetResponse sheet = SheetResponse.of(id, store);
            sheet.periods().stream().filter(p -> p.name().equals(name) && !p.closed() && !p.soft()).findFirst()
                    .ifPresent(p -> closeAt(sheet, p, user, store, audit, true));
        }
    }

    /** Each person's due-total and carried figure for the period, by person id. */
    static Map<Long, SheetStore.FixedFigures> figures(SheetResponse sheet, String period) {
        Map<Long, SheetStore.FixedFigures> map = new HashMap<>();
        for (PersonResponse p : sheet.people()) {
            for (PersonPeriodResponse f : p.periods()) {
                if (f.name().equals(period)) {
                    map.put(p.id(), new SheetStore.FixedFigures(new BigDecimal(f.dueTotal()),
                            new BigDecimal(f.carried())));
                }
            }
        }
        return map;
    }
}
