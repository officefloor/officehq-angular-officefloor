package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The people on the sheet, in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository repository,
            ObjectResponse<List<PersonResponse>> response) {
        response.send(repository.list(sheetId == null ? "" : sheetId.trim()).stream()
                .map(PersonResponse::from).toList());
    }
}
