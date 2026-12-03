package net.officefloor.hq.app.pool;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
 * The pools for each period: for a closed or soft-closed one, as they stood the moment it was (see
 * {@link PoolCutFreezer}); for any other whose to-date is on or before the sheet's today (or the screen's as-of
 * date), as they stood at its end — the pools, their members, the people (retirement and holds) and the pot as
 * they were then, with that day as the sheet's today. Read in a transaction of its own that is always rolled back.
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
        return history(sheetId, asOf, null);
    }

    /** As {@link #history(String, String)}, the periods ended by the preview date (if any) standing for those ended by today. */
    public List<PoolHistoryResponse.PeriodPools> history(String sheetId, String asOf, String preview) {
        LocalDate previewDate = AsOfView.date(preview);
        LocalDate asOfDate = AsOfView.date(asOf);
        List<Date> found = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (found.isEmpty()) {
            return List.of();
        }
        LocalDate today = previewDate != null ? previewDate : asOfDate != null ? asOfDate : found.get(0).toLocalDate();
        if (asOfDate == null) {
            Map<String, String> frozen = periods.frozenPoolCuts(sheetId);
            // only start the (rolled back) read when some period not closed has ended by today
            boolean anyLive = periods.list(sheetId).stream().anyMatch(p -> !frozen.containsKey(p.name())
                    && p.to() != null && !LocalDate.parse(p.to()).isAfter(today));
            if (!anyLive) {
                return frozen.values().stream().map(PoolCutFreezer::thaw)
                        .sorted(Comparator.comparing(PoolHistoryResponse.PeriodPools::to)).toList();
            }
        }
        return rolledBack.execute(status -> {
            status.setRollbackOnly();
            if (asOfDate != null) {
                snapshots.putBack(sheetId, asOfDate);
            }
            // a closed or soft-closed period keeps its pools as they stood the moment it was
            Map<String, String> frozen = periods.frozenPoolCuts(sheetId);
            List<PeriodResponse> list = periods.list(sheetId);
            List<PoolHistoryResponse.PeriodPools> out = new ArrayList<>();
            for (PeriodResponse period : list) {
                String json = frozen.get(period.name());
                if (json != null) {
                    out.add(PoolCutFreezer.thaw(json));
                }
            }
            // latest first: each put back is of an earlier day than the one before it
            List<PeriodResponse> latestFirst = new ArrayList<>(list.stream()
                    .filter(p -> !frozen.containsKey(p.name()) && p.to() != null
                            && !LocalDate.parse(p.to()).isAfter(today))
                    .toList());
            latestFirst.sort(Comparator.comparing(PeriodResponse::to).reversed());
            for (PeriodResponse period : latestFirst) {
                LocalDate end = LocalDate.parse(period.to());
                snapshots.putBack(sheetId, end);
                List<PoolHistoryResponse.PersonThen> then = people.list(sheetId).stream()
                        .map(p -> new PoolHistoryResponse.PersonThen(p.id(), p.retiredFrom(), p.holds())).toList();
                String pot = settings.pot(sheetId).map(v -> v.setScale(2).toPlainString()).orElse(null);
                out.add(new PoolHistoryResponse.PeriodPools(period.name(), period.to(), period.to(), pot,
                        pools.list(sheetId), then));
            }
            out.sort(Comparator.comparing(PoolHistoryResponse.PeriodPools::to));
            return out;
        });
    }
}
