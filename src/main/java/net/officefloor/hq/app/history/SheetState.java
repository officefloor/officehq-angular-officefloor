package net.officefloor.hq.app.history;

import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.person.Patron;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonWatch;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.setting.Delegation;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.Statement;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** A copy of everything a sheet's screen shows: the sheet (its today and dated settings), its rates, its
 *  people (grades, holds, retirement, terms), its claims (status, figures, bindings), its statements,
 *  periods, roles, patrons, watches and delegations. Kept as JSON of the entities' fields; restored as
 *  detached entities that are never saved. Captured by {@link SheetHistories}. */
public class SheetState {

    private static final JsonMapper JSON = JsonMapper.builder()
            .changeDefaultVisibility(vc -> vc.withVisibility(PropertyAccessor.ALL, Visibility.NONE)
                    .withVisibility(PropertyAccessor.FIELD, Visibility.ANY))
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public Sheet sheet;
    public List<Rate> rates = new ArrayList<>();
    public List<Person> people = new ArrayList<>();
    /** The sheet's claims as listed: each person's newest (or most recently moved to them) first. */
    public List<Claim> claims = new ArrayList<>();
    public List<Statement> statements = new ArrayList<>();
    public List<Period> periods = new ArrayList<>();
    public List<SheetRole> roles = new ArrayList<>();
    public List<Patron> patrons = new ArrayList<>();
    public List<PersonWatch> watches = new ArrayList<>();
    public List<Delegation> delegations = new ArrayList<>();

    /** This state as JSON. */
    public String toJson() {
        return JSON.writeValueAsString(this);
    }

    /** The state held in {@code json}. */
    public static SheetState restore(String json) {
        return JSON.readValue(json, SheetState.class);
    }

    /** The person of {@code id} in this state, or null when they were not on the sheet then. */
    public Person person(Long id) {
        return people.stream().filter(p -> id.equals(p.getId())).findFirst().orElse(null);
    }

    /** The claims of the person of {@code personId} in this state, newest first. */
    public List<Claim> claimsOf(Long personId) {
        return claims.stream().filter(c -> personId.equals(c.getPersonId())).toList();
    }
}
