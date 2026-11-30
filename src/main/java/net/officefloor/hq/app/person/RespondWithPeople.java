package net.officefloor.hq.app.person;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

public class RespondWithPeople {
    public void respond(@PathVariable("sheetId") String sheetId, PersonRepository people,
            ObjectResponse<PeopleResponse> response) {
        response.send(new PeopleResponse(people.list(sheetId.trim())));
    }
}
