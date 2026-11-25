package net.officefloor.hq.app.statement;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.WatchStore;
import net.officefloor.hq.app.settings.Settings;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.DatedSettings;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * How each sheet stood at the end of each of its days. After every change (see
 * {@link net.officefloor.hq.app.Audit#change}) the sheet's people, claims, rates and settings are
 * recorded against the sheet's today then, replacing that day's record; {@link #asOf} reads back the
 * record of the latest day on or before a date: the sheet with every change made while its today
 * was on or before that date, and none made later.
 */
@Service
public class SheetHistory {

    /** The sheet as it stood: its people (with their grades, holds and retirement), its claims (with
     *  their status, figures and bindings), its rates, its dated settings and its policy date, and its
     *  pools and crews as stored (null in a record made before they were kept). */
    public record State(List<Person> people, List<Claim> claims, List<Rate> rates, DatedSettings dated,
            String policy, List<Period> periods, Settings settings, List<StatementSummary> statements,
            Map<String, List<Long>> watches, boolean archived,
            net.officefloor.hq.app.pool.PoolStore.PoolData pools) implements Serializable {

        /** A sheet with nothing on it: how every sheet stood before its first change. */
        public static State empty() {
            return new State(List.of(), List.of(), List.of(), new DatedSettings(Map.of()), null, List.of(),
                    null, List.of(), Map.of(), false,
                    net.officefloor.hq.app.pool.PoolStore.PoolData.empty());
        }

        /** The ids of the people the user watched. */
        public List<Long> watchedBy(String user) {
            return watches == null ? List.of() : watches.getOrDefault(user, List.of());
        }

        public Person person(long id) {
            for (Person p : people) if (p.id() == id) return p;
            return null;
        }

        public List<Claim> claimsOf(long personId) {
            return claims.stream().filter(c -> c.personId() == personId).toList();
        }

        /** The policy date in force on {@code date}: the one set then, else {@code date} itself. */
        public LocalDate policyDate(LocalDate date) {
            return policy == null ? date : LocalDate.parse(policy);
        }
    }

    private static final Object PENDING = new Object();

    private final JdbcTemplate jdbc;
    private final SheetStore sheets;
    private final PersonStore people;
    private final ClaimStore claims;
    private final RateStore rates;
    private final SettingsStore settings;
    private final PeriodStore periods;
    private final StatementStore statements;
    private final WatchStore watches;
    private final net.officefloor.hq.app.pool.PoolStore pools;

    public SheetHistory(JdbcTemplate jdbc, SheetStore sheets, PersonStore people, ClaimStore claims,
            RateStore rates, SettingsStore settings, PeriodStore periods, StatementStore statements,
            WatchStore watches, net.officefloor.hq.app.pool.PoolStore pools) {
        this.pools = pools;
        this.periods = periods;
        this.statements = statements;
        this.watches = watches;
        this.jdbc = jdbc;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.settings = settings;
    }

    /** The sheet has changed: record how it stands once the change is complete (just before its
     *  transaction commits, or at once when there is none). */
    public void changed(String sheetId) {
        if (sheetId == null || sheetId.isEmpty()) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            String key = SheetHistory.class.getName() + ":" + sheetId;
            if (TransactionSynchronizationManager.hasResource(key)) return;
            TransactionSynchronizationManager.bindResource(key, PENDING);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void beforeCommit(boolean readOnly) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(key);
                    record(sheetId);
                }

                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(key);
                }
            });
        } else {
            record(sheetId);
        }
    }

    /** Record how the sheet stands now against its today. */
    public synchronized void record(String sheetId) {
        LocalDate today = sheets.today(sheetId);
        if (today == null) return;
        // the policy date as set: when none is set, the date a figure is taken on serves
        List<Date> policy = jdbc.query("SELECT policy_date FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate("policy_date"), sheetId);
        String setPolicy = policy.isEmpty() || policy.get(0) == null ? null : policy.get(0).toLocalDate().toString();
        State state = new State(List.copyOf(people.list(sheetId)), List.copyOf(claims.list(sheetId)),
                List.copyOf(rates.list(sheetId)), settings.dated(sheetId), setPolicy,
                List.copyOf(periods.list(sheetId)), settings.get(sheetId), List.copyOf(statements.list(sheetId)),
                new java.util.TreeMap<>(watches.all(sheetId)), sheets.archived(sheetId), pools.data(sheetId));
        byte[] bytes = write(state);
        int n = jdbc.update("UPDATE sheet_as_of SET state = ? WHERE sheet_id = ? AND made_on = ?", bytes, sheetId,
                Date.valueOf(today));
        if (n == 0)
            jdbc.update("INSERT INTO sheet_as_of (sheet_id, made_on, state) VALUES (?, ?, ?)", sheetId,
                    Date.valueOf(today), bytes);
    }

    /** The sheet as it stood at the end of {@code date}; null when nothing had been changed by then. */
    public State asOf(String sheetId, LocalDate date) {
        List<byte[]> found = jdbc.query("SELECT state FROM sheet_as_of WHERE sheet_id = ? AND made_on <= ?"
                + " ORDER BY made_on DESC FETCH FIRST 1 ROW ONLY", (rs, i) -> rs.getBytes("state"), sheetId,
                Date.valueOf(date));
        return found.isEmpty() ? null : read(found.get(0));
    }

    /** The as-of date a screen asked for (yyyy-mm-dd); null when none (or not a date): the sheet as it is now. */
    public static LocalDate asOfParam(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    /**
     * The sheet as a screen viewing it as of {@code date} shows it: as it stood at the end of the
     * latest day on or before the date (empty when nothing had been changed by then), with every
     * figure that goes by the sheet's today taken on {@code date} instead.
     */
    public State view(String sheetId, LocalDate date) {
        State s = asOf(sheetId, date);
        if (s == null) s = State.empty();
        String on = date.toString();
        List<Person> shown = s.people().stream().map(p -> new Person(p.id(), p.name(), p.gradeOn(on), p.version(),
                p.retiredFrom(), p.held(), p.patrons(), p.grades(), p.holds(), p.termsOn(on), p.contact(), p.aliases(), p.clashing(), p.origin(), p.retirements(), p.tags(), p.termsDated(), p.flagReason(), p.flagUntil(), p.approver())).toList();
        Settings base = s.settings() != null ? s.settings()
                : new Settings(null, List.of(), null, 0, null, "", "", null, null, null, Map.of(), "", List.of(), "", "", "", 1, "", "", "", "", "", "", "", "", "", "", List.of());
        DatedSettings dated = s.dated() == null ? new DatedSettings(Map.of()) : s.dated();
        return new State(shown, s.claims(), s.rates(), dated, s.policy(), s.periods(),
                SettingsStore.on(base, dated, date), s.statements(), s.watches(), s.archived(), s.pools());
    }

    private static byte[] write(State state) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(state);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static State read(byte[] bytes) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (State) in.readObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
