package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.settings.Settings;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.SheetHistory;
import org.springframework.stereotype.Service;

/**
 * The sheet's pools as the screen shows them: their cuts now, and each member's cut as it stood at
 * the end of every period whose to-date is on or before the sheet's today — the pools, their members,
 * the pot and the holds as they were then (from the sheet's history), with that day as the sheet's today.
 * A closed or soft-closed period shows instead each member's cut fixed when it was closed (whatever its
 * to-date; blank for a member or pool added since), until it is reopened.
 */
@Service
public class PoolCuts {

    private final PoolStore store;
    private final SheetHistory history;
    private final SheetStore sheets;
    private final PeriodStore periods;
    private final SettingsStore settings;

    public PoolCuts(PoolStore store, SheetHistory history, SheetStore sheets, PeriodStore periods,
            SettingsStore settings) {
        this.store = store;
        this.history = history;
        this.sheets = sheets;
        this.periods = periods;
        this.settings = settings;
    }

    /** The sheet's pools now, with each member's cut at the end of each past period. */
    public List<Pool> list(String sheetId) {
        return list(sheetId, null);
    }

    /** The sheet's pools as of {@code on} (null: now), with each member's cut at the end of each period
     *  ending on or before that day. */
    public List<Pool> list(String sheetId, LocalDate on) {
        LocalDate today = on != null ? on : sheets.today(sheetId);
        List<Pool> pools;
        List<Period> shown;
        if (on == null) {
            pools = store.list(sheetId, null);
            shown = periods.list(sheetId);
        } else {
            SheetHistory.State view = history.view(sheetId, on);
            // the pools, the pot and the holds as they stood then
            PoolStore.PoolData data = view.pools() == null ? store.data(sheetId) : view.pools();
            String day = on.toString();
            Set<Long> held = new HashSet<>();
            for (Person p : view.people()) if (p.heldOn(day)) held.add(p.id());
            pools = PoolStore.compute(data, on, pot(view.settings()), held);
            shown = view.periods();
        }
        if (today == null) return pools;
        Map<String, Map<String, Map<String, String>>> byPeriod = new java.util.LinkedHashMap<>();
        for (Period p : shown) {
            if (p.to() == null || byPeriod.containsKey(p.name())) continue;
            if (p.closed() || p.soft()) {
                // fixed at closing: shown from then on, whatever its to-date
                Map<String, Map<String, String>> fixed = periods.fixedPoolCuts(sheetId, p.name());
                if (!fixed.isEmpty() || on == null) {
                    byPeriod.put(p.name(), fixed);
                    continue;
                }
            }
            LocalDate end = LocalDate.parse(p.to());
            if (end.isAfter(today)) continue;
            byPeriod.put(p.name(), cutsAt(sheetId, end, on == null && end.equals(today) ? pools : null));
        }
        List<Pool> out = new ArrayList<>();
        for (Pool pool : pools) {
            List<PoolMember> members = new ArrayList<>();
            for (PoolMember m : pool.members()) {
                List<PeriodCut> cuts = new ArrayList<>();
                byPeriod.forEach((period, then) -> {
                    String cut = then.getOrDefault(pool.name(), Map.of()).get(m.key());
                    cuts.add(new PeriodCut(period, cut == null ? "" : cut));
                });
                members.add(m.withPeriodCuts(List.copyOf(cuts)));
            }
            out.add(new Pool(pool.name(), members, pool.totalShare(), pool.balanced(), pool.crew()));
        }
        return out;
    }

    /** Each pool's members' cuts (by pool name, then member key) as they stood at the end of {@code end};
     *  {@code live} the pools as they stand now when {@code end} is the sheet's today. */
    private Map<String, Map<String, String>> cutsAt(String sheetId, LocalDate end, List<Pool> live) {
        List<Pool> then;
        if (live != null) {
            then = live;
        } else {
            SheetHistory.State state = history.view(sheetId, end);
            PoolStore.PoolData data = state.pools() == null ? PoolStore.PoolData.empty() : state.pools();
            String on = end.toString();
            Set<Long> held = new HashSet<>();
            for (Person p : state.people()) if (p.heldOn(on)) held.add(p.id());
            then = PoolStore.compute(data, end, pot(state.settings()), held);
        }
        Map<String, Map<String, String>> out = new HashMap<>();
        for (Pool pool : then) {
            Map<String, String> cuts = new HashMap<>();
            for (PoolMember m : pool.members()) cuts.put(m.key(), m.cut());
            out.put(pool.name(), cuts);
        }
        return out;
    }

    private static BigDecimal pot(Settings settings) {
        String pot = settings == null ? null : settings.pot();
        return pot == null || pot.isBlank() ? null : new BigDecimal(pot).setScale(2);
    }
}
