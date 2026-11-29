package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the ids of the people the user watches on the sheet (as started by the as-of date, when given). */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            @RequestParam(value = "asOf", required = false) String asOf,
            PersonRepository repository, ObjectResponse<List<Long>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        var date = AsOfDate.parse(asOf);
        response.send(date == null ? repository.watchedBy(id, user) : repository.watchedByAsOf(id, user, date));
    }
}
