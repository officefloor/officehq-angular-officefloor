package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the ids of the people the user watches on the sheet. */
public class ListWatches {
    public void list(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            PersonRepository repository, ObjectResponse<List<Long>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        response.send(repository.watchedBy(id, user));
    }
}
