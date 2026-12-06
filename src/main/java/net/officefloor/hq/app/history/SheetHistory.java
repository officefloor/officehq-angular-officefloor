package net.officefloor.hq.app.history;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.officefloor.hq.app.claim.ClaimLog;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Keeps each sheet's history: a snapshot of the sheet after every change (taken as the change is audited, in the
 * change's own transaction, so a change that is undone keeps none), with the sheet's today when it was made.
 */
@Service
public class SheetHistory {

    private final JdbcTemplate jdbc;
    private final PersonRepository people;
    private final ClaimRepository claims;
    private final RateRepository rates;
    private final SettingsRepository settings;
    private final PeriodRepository periods;
    private final SheetRepository sheets;
    private final ClaimLog log;
    private final WatchRepository watches;
    private final net.officefloor.hq.app.pool.PoolRepository pools;

    public SheetHistory(JdbcTemplate jdbc, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings, PeriodRepository periods, ClaimLog log, WatchRepository watches, SheetRepository sheets,
            net.officefloor.hq.app.pool.PoolRepository pools) {
        this.jdbc = jdbc;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.settings = settings;
        this.periods = periods;
        this.log = log;
        this.watches = watches;
        this.sheets = sheets;
        this.pools = pools;
    }

    /** Records the sheet as it now stands, at its today; nothing when the sheet does not exist. */
    public void capture(String sheetId) {
        List<Date> todays = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (todays.isEmpty() || todays.get(0) == null) return;
        LocalDate today = todays.get(0).toLocalDate();
        Map<Long, List<String>> lines = new HashMap<>();
        log.linesBySheet(sheetId).forEach((id, l) -> lines.put(id, new ArrayList<>(l)));
        Map<String, Set<Long>> watching = new TreeMap<>();
        watches.watchesBySheet(sheetId).forEach((u, ids) -> watching.put(u, new HashSet<>(ids)));
        SheetSnapshot snapshot = new SheetSnapshot(today, new ArrayList<>(people.list(sheetId)),
                new ArrayList<>(claims.list(sheetId)), new ArrayList<>(rates.list(sheetId)),
                new TreeMap<>(settings.history(sheetId)), settings.policyDateSet(sheetId),
                new ArrayList<>(periods.list(sheetId)), lines, new ArrayList<>(settings.roles(sheetId)),
                new TreeMap<>(settings.permissions(sheetId)), settings.periodNumberingFrom(sheetId),
                settings.graceDays(sheetId), new ArrayList<>(settings.delegations(sheetId)), watching,
                sheets.isArchived(sheetId), settings.entryDate(sheetId),
                new HashMap<>(claims.voidReasons(sheetId)), settings.pot(sheetId), new ArrayList<>(pools.list(sheetId)),
                new ArrayList<>(settings.policyVersions(sheetId)));
        jdbc.update("INSERT INTO sheet_snapshot (sheet_id, today, data) VALUES (?, ?, ?)", sheetId,
                Date.valueOf(today), serialize(snapshot));
    }

    /**
     * The sheet as it stood at the end of a date: after the last change made while the sheet's today was on or
     * before it; null when no change was made by then.
     */
    public SheetSnapshot asOf(String sheetId, LocalDate date) {
        List<byte[]> found = jdbc.query("SELECT data FROM sheet_snapshot WHERE sheet_id = ? AND today <= ?"
                + " ORDER BY id DESC LIMIT 1", (rs, i) -> rs.getBytes(1), sheetId, Date.valueOf(date));
        return found.isEmpty() ? null : deserialize(found.get(0));
    }

    /**
     * The id of the snapshot that is the sheet as it stood at the end of a date (see {@link #asOf}); null when no
     * change was made by then.
     */
    public Long asOfId(String sheetId, LocalDate date) {
        List<Long> found = jdbc.queryForList("SELECT id FROM sheet_snapshot WHERE sheet_id = ? AND today <= ?"
                + " ORDER BY id DESC LIMIT 1", Long.class, sheetId, Date.valueOf(date));
        return found.isEmpty() ? null : found.get(0);
    }

    /**
     * The sheet as it stood when the snapshot with this id (of any sheet) was taken: its latest snapshot taken by
     * then, whatever its today; an empty sheet (at {@code date}) when none was.
     */
    public SheetSnapshot atOrEmpty(String sheetId, long snapshotId, LocalDate date) {
        List<byte[]> found = jdbc.query("SELECT data FROM sheet_snapshot WHERE sheet_id = ? AND id <= ?"
                + " ORDER BY id DESC LIMIT 1", (rs, i) -> rs.getBytes(1), sheetId, snapshotId);
        return found.isEmpty() ? SheetSnapshot.empty(date) : deserialize(found.get(0));
    }

    /** The sheet as it stood at the end of a date (see {@link #asOf}); an empty sheet when no change was made by then. */
    public SheetSnapshot asOfOrEmpty(String sheetId, LocalDate date) {
        SheetSnapshot found = asOf(sheetId, date);
        return found == null ? SheetSnapshot.empty(date) : found;
    }

    private static byte[] serialize(SheetSnapshot snapshot) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(snapshot);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static SheetSnapshot deserialize(byte[] data) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            return (SheetSnapshot) in.readObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
