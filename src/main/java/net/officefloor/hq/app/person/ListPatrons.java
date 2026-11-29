package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every person's patrons on the sheet, as person/patron id pairs. */
public class ListPatrons {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository repository,
            ObjectResponse<List<PatronLink>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(repository.patrons(id));
    }
}
