package net.officefloor.hq.app.history;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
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

    public SheetHistory(JdbcTemplate jdbc, PersonRepository people, ClaimRepository claims, RateRepository rates,
            SettingsRepository settings) {
        this.jdbc = jdbc;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.settings = settings;
    }

    /** Records the sheet as it now stands, at its today; nothing when the sheet does not exist. */
    public void capture(String sheetId) {
        List<Date> todays = jdbc.queryForList("SELECT today FROM sheet WHERE id = ?", Date.class, sheetId);
        if (todays.isEmpty() || todays.get(0) == null) return;
        LocalDate today = todays.get(0).toLocalDate();
        SheetSnapshot snapshot = new SheetSnapshot(today, List.copyOf(people.list(sheetId)),
                List.copyOf(claims.list(sheetId)), List.copyOf(rates.list(sheetId)),
                new java.util.TreeMap<>(settings.history(sheetId)), settings.policyDateSet(sheetId));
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
