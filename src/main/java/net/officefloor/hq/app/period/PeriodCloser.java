package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.pool.Pool;
import net.officefloor.hq.app.pool.PoolMember;
import net.officefloor.hq.app.pool.PoolStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import org.springframework.stereotype.Service;

/** Closes a period, fixing each person's due-total and carried figure for it at that moment, and records PERIOD_CLOSED.
 *  Used by a close by hand and by the automatic close of a today change (grace days). */
@Service
public class PeriodCloser {

    private final PeriodStore store;
    private final SettingsStore settings;
    private final Rollup rollup;
    private final Audit audit;
    private final PoolStore pools;

    public PeriodCloser(PeriodStore store, SettingsStore settings, Rollup rollup, Audit audit, PoolStore pools) {
        this.pools = pools;
        this.store = store;
        this.settings = settings;
        this.rollup = rollup;
        this.audit = audit;
    }

    /** Close the open period and audit it (with {@code auto=yes} when automatic); null when it was
     *  closed meanwhile. */
    public Period close(String sheet, Period p, String user, boolean auto) {
        Map<Long, Long> byPerson = rollup.dueCentsByPersonBetween(sheet, p.from(), p.to());
        Map<Long, Long> carried = rollup.carriedCentsByPerson(sheet, store.list(sheet), p);
        if (!store.close(sheet, p.name(), byPerson, carried, poolCuts(sheet), user, false)) return null;
        Period saved = store.find(sheet, p.name());
        if (auto)
            audit.change("PERIOD_CLOSED", sheet, user, "period=" + saved.name(), "total=" + saved.closedTotal(), "auto=yes");
        else
            audit.change("PERIOD_CLOSED", sheet, user, "period=" + saved.name(), "total=" + saved.closedTotal());
        return saved;
    }

    /** Soft-close the open period, fixing its figures while its claims can still change, and record
     *  PERIOD_SOFT_CLOSED; null when it was closed meanwhile. */
    public Period softClose(String sheet, Period p, String user) {
        Map<Long, Long> byPerson = rollup.dueCentsByPersonBetween(sheet, p.from(), p.to());
        Map<Long, Long> carried = rollup.carriedCentsByPerson(sheet, store.list(sheet), p);
        if (!store.close(sheet, p.name(), byPerson, carried, poolCuts(sheet), user, true)) return null;
        Period saved = store.find(sheet, p.name());
        audit.change("PERIOD_SOFT_CLOSED", sheet, user, "period=" + saved.name(), "total=" + saved.closedTotal());
        return saved;
    }

    /** With grace days set, close every open (not soft-closed) period whose to-date plus the grace days is before
     *  today, in order of their to-dates. */
    public void closeLapsed(String sheet, String user, LocalDate today) {
        Integer grace = settings.graceDays(sheet);
        if (grace == null || today == null) return;
        List<Period> lapsed = store.list(sheet).stream()
                .filter(p -> !p.closed() && !p.soft() && LocalDate.parse(p.to()).plusDays(grace).isBefore(today))
                .sorted(Comparator.comparing(Period::to))
                .toList();
        for (Period p : lapsed) close(sheet, p, user, true);
    }

    /** Each pool member's cut as the pools stand now (by pool name, then member key). */
    private Map<String, Map<String, String>> poolCuts(String sheet) {
        Map<String, Map<String, String>> out = new java.util.LinkedHashMap<>();
        for (Pool pool : pools.list(sheet)) {
            Map<String, String> cuts = new java.util.LinkedHashMap<>();
            for (PoolMember m : pool.members()) cuts.put(m.key(), m.cut() == null ? "" : m.cut());
            out.put(pool.name(), cuts);
        }
        return out;
    }
}
