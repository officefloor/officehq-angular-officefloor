package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the people on the sheet, in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository repository,
            ObjectResponse<List<PersonResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(repository.list(id).stream().map(PersonResponse::from).toList());
    }
}
