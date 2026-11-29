package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with every person's aliases on the sheet, as person/alias pairs (as added by the as-of date, when given). */
public class ListAliases {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            PersonRepository repository, ObjectResponse<List<AliasLink>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        response.send(repository.aliasLinks(id, date));
    }
}
