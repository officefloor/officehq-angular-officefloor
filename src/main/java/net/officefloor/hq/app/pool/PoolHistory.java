package net.officefloor.hq.app.pool;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.hq.app.asof.SheetSnapshots;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.period.PeriodResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The pools as they stood at the end of each period whose to-date is on or before the sheet's today (or the
 * screen's as-of date): the pools, their members, the people (retirement and holds) and the pot as they were then,
 * with that day as the sheet's today. Read in a transaction of its own that is always rolled back.
 */
@Service
public class PoolHistory {

    private final SheetSnapshots snapshots;
    private final PoolRepository pools;
    private final PeriodRepository periods;
    private final PersonRepository people;
    private final SettingsRepository settings;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate rolledBack;

    public PoolHistory(SheetSnapshots snapshots, PoolRepository pools, PeriodRepository periods,
            PersonRepository people, SettingsRepository settings, JdbcTemplate jdbc,
            PlatformTransactionManager transactions) {
        this.snapshots = snapshots;
        this.pools = pools;
        this.periods = periods;
        this.people = people;
        this.settings = settings;
        this.jdbc = jdbc;
        this.rolledBack = new TransactionTemplate(transactions);
        this.rolledBack.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public List<PoolHistoryResponse.PeriodPools> history(String sheetId, String asOf) {
        LocalDate asOfDate = AsOfView.date(asOf);
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (found.isEmpty()) {
            return List.of();
        }
        LocalDate today = asOfDate != null ? asOfDate : found.get(0).toLocalDate();
        // only start the (rolled back) read when some period has ended by today
        List<PeriodResponse> ended = periods.list(sheetId).stream()
                .filter(p -> p.to() != null && !LocalDate.parse(p.to()).isAfter(today)).toList();
        if (ended.isEmpty() && asOfDate == null) {
            return List.of();
        }
        return rolledBack.execute(status -> {
            status.setRollbackOnly();
            List<PeriodResponse> list = ended;
            if (asOfDate != null) {
                snapshots.putBack(sheetId, asOfDate);
                list = periods.list(sheetId).stream()
                        .filter(p -> p.to() != null && !LocalDate.parse(p.to()).isAfter(asOfDate)).toList();
            }
            // latest first: each put back is of an earlier day than the one before it
            List<PeriodResponse> latestFirst = new ArrayList<>(list);
            latestFirst.sort(Comparator.comparing(PeriodResponse::to).reversed());
            List<PoolHistoryResponse.PeriodPools> out = new ArrayList<>();
            for (PeriodResponse period : latestFirst) {
                LocalDate end = LocalDate.parse(period.to());
                snapshots.putBack(sheetId, end);
                List<PoolHistoryResponse.PersonThen> then = people.list(sheetId).stream()
                        .map(p -> new PoolHistoryResponse.PersonThen(p.id(), p.retiredFrom(), p.holds())).toList();
                String pot = settings.pot(sheetId).map(v -> v.setScale(2).toPlainString()).orElse(null);
                out.add(new PoolHistoryResponse.PeriodPools(period.name(), period.to(), pot, pools.list(sheetId),
                        then));
            }
            return out;
        });
    }
}
