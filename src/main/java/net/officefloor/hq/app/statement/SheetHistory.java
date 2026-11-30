package net.officefloor.hq.app.statement;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rate.RateResponse;
import net.officefloor.hq.app.settings.DatedValue;
import net.officefloor.hq.app.settings.SettingsRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the sheet as it stood at the end of each of its todays (taken as the sheet's today changes), so a
 * statement can be worked as of an earlier date: from the state kept at the end of the latest today on or
 * before it.
 */
@Repository
public class SheetHistory {

    /**
     * What a statement is worked from: the people, every claim, the rates, the dated settings by key (oldest
     * from-date first), the policy date (null: blank) and the date of each opened claim by number.
     */
    public record State(List<PersonResponse> people, List<ClaimResponse> claims, List<RateResponse> rates,
            Map<String, List<DatedValue>> settings, String policyDate, Map<String, String> numberDates) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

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

    /** Keep the sheet as it stands now as the end of the given today. */
    public void keep(String sheetId, LocalDate today) {
        State state = new State(people.list(sheetId), claims.list(sheetId), rates.effective(sheetId),
                settings.history(sheetId), settings.policyDate(sheetId).map(Object::toString).orElse(null),
                claims.numberDates(sheetId));
        jdbc.update("INSERT INTO sheet_history (sheet_id, today, state) VALUES (?, ?, ?)", sheetId,
                Date.valueOf(today), JSON.writeValueAsString(state));
    }

    /** The sheet as it stood at the end of a date: as kept at the end of the latest today on or before it. */
    public Optional<State> asOf(String sheetId, LocalDate date) {
        List<String> found = jdbc.queryForList("SELECT state FROM sheet_history WHERE sheet_id = ? AND today <= ? "
                + "ORDER BY id DESC FETCH FIRST 1 ROW ONLY", String.class, sheetId, Date.valueOf(date));
        return found.isEmpty() ? Optional.empty() : Optional.of(JSON.readValue(found.get(0), State.class));
    }
}
