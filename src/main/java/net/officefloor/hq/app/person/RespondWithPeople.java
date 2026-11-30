package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

public class RespondWithPeople {
    public void respond(@PathVariable("sheetId") String sheetId, PersonRepository people, ClaimRepository claims,
            RateRepository rates, PeriodRepository periods, ObjectResponse<PeopleResponse> response) {
        String id = sheetId.trim();
        response.send(new PeopleResponse(people.list(id), claims.list(id), rates.list(id), periods.list(id), people.patrons(id), people.watches(id)));
    }
}
