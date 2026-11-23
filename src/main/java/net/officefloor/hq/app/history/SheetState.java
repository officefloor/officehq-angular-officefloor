package net.officefloor.hq.app.history;

import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** A copy of everything a sheet's figures use: the sheet (its today and dated settings), its rates, its
 *  people (grades, holds, retirement, terms) and its claims (status, figures, bindings). Kept as JSON of
 *  the entities' fields; restored as detached entities that are never saved. */
public class SheetState {

    private static final JsonMapper JSON = JsonMapper.builder()
            .changeDefaultVisibility(vc -> vc.withVisibility(PropertyAccessor.ALL, Visibility.NONE)
                    .withVisibility(PropertyAccessor.FIELD, Visibility.ANY))
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public Sheet sheet;
    public List<Rate> rates = new ArrayList<>();
    public List<Person> people = new ArrayList<>();
    public List<Claim> claims = new ArrayList<>();

    /** The sheet's state now, as JSON. */
    public static String capture(Sheet sheet, PersonRepository people, ClaimRepository claims, RateRepository rates) {
        SheetState state = new SheetState();
        state.sheet = sheet;
        state.rates = new ArrayList<>(rates.findBySheetId(sheet.getId()));
        state.people = new ArrayList<>(people.findBySheetIdOrderByIdAsc(sheet.getId()));
        state.claims = new ArrayList<>(claims.findBySheetIdOrderByIdDesc(sheet.getId()));
        return JSON.writeValueAsString(state);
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
