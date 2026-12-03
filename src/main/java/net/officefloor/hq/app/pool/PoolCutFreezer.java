package net.officefloor.hq.app.pool;

import java.sql.Date;
import java.util.List;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Takes the pools, the people (retirement and holds) and the pot as they stand now, with the sheet's today, so
 * a period closed (or soft-closed) now keeps each pool member's cut for it as it stood at that moment.
 */
@Component
public class PoolCutFreezer {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final PoolRepository pools;
    private final PersonRepository people;
    private final SettingsRepository settings;
    private final JdbcTemplate jdbc;

    public PoolCutFreezer(PoolRepository pools, PersonRepository people, SettingsRepository settings,
            JdbcTemplate jdbc) {
        this.pools = pools;
        this.people = people;
        this.settings = settings;
        this.jdbc = jdbc;
    }

    /** The pools as they stand now for the period (its name and to-date), as stored JSON. */
    public String freeze(String sheetId, String period, String to) {
        String today = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId).stream()
                .findFirst().map(d -> d.toLocalDate().toString()).orElse(null);
        List<PoolHistoryResponse.PersonThen> now = people.list(sheetId).stream()
                .map(p -> new PoolHistoryResponse.PersonThen(p.id(), p.retiredFrom(), p.holds())).toList();
        String pot = settings.pot(sheetId).map(v -> v.setScale(2).toPlainString()).orElse(null);
        return JSON.writeValueAsString(
                new PoolHistoryResponse.PeriodPools(period, today, to, pot, pools.list(sheetId), now));
    }

    /** A stored freeze read back. */
    public static PoolHistoryResponse.PeriodPools thaw(String json) {
        return JSON.readValue(json, PoolHistoryResponse.PeriodPools.class);
    }
}
