package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * The pools fixed for each closed (or soft-closed) period: the pools, pot and people as they stood at the moment it
 * closed, with the sheet's today then as its date. Reopening the period removes them, so its cuts are live again.
 */
@Service
public class PoolSnapshots {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;
    private final PoolStore pools;
    private final PersonStore people;
    private final SettingsStore settings;

    public PoolSnapshots(JdbcTemplate jdbc, SheetStore sheets, PoolStore pools, PersonStore people,
            SettingsStore settings) {
        this.jdbc = jdbc;
        this.sheets = sheets;
        this.pools = pools;
        this.people = people;
        this.settings = settings;
    }

    /** Fix the pools for the period as they stand now (replacing any fixed before). */
    public void fix(String sheet, String period) {
        BigDecimal pot = settings.pot(sheet);
        PoolHistory now = new PoolHistory(period, sheets.today(sheet).toString(), pools.list(sheet),
                pot == null ? null : pot.setScale(2).toPlainString(),
                people.list(sheet).stream()
                        .map(x -> new PoolHistory.PersonState(x.id(), x.retiredFrom(), x.holds()))
                        .toList());
        drop(sheet, period);
        jdbc.update("INSERT INTO period_pool_snapshot (sheet_id, period_name, snapshot) VALUES (?, ?, ?)", sheet,
                period, JSON.writeValueAsString(now));
    }

    /** Remove the pools fixed for the period (it is live again). */
    public void drop(String sheet, String period) {
        jdbc.update("DELETE FROM period_pool_snapshot WHERE sheet_id = ? AND period_name = ?", sheet, period);
    }

    /** The pools fixed for each closed period of the sheet, by period name. */
    public Map<String, PoolHistory> fixed(String sheet) {
        Map<String, PoolHistory> out = new HashMap<>();
        jdbc.query("SELECT period_name, snapshot FROM period_pool_snapshot WHERE sheet_id = ?", rs -> {
            out.put(rs.getString(1), JSON.readValue(rs.getString(2), PoolHistory.class));
        }, sheet);
        return out;
    }
}
