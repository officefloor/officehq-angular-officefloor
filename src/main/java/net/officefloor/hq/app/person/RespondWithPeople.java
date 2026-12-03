package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.web.ObjectResponse;
import net.officefloor.hq.app.asof.AsOfView;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class RespondWithPeople {
    public void respond(@PathVariable("sheetId") String sheetId, PersonRepository people, ClaimRepository claims,
            RateRepository rates, PeriodRepository periods, @RequestParam(name = AsOfView.PARAM, required = false) String asOf,
            @RequestParam(name = AsOfView.PREVIEW, required = false) String preview,
            AsOfView view, ObjectResponse<PeopleResponse> response) {
        String id = sheetId.trim();
        response.send(view.read(id, asOf, preview, () -> new PeopleResponse(people.list(id), claims.list(id), rates.list(id),
                periods.list(id), people.patrons(id), people.watches(id), claims.usedTags(id), rates.inherited(id),
                rates.kept(id))));
    }
}
