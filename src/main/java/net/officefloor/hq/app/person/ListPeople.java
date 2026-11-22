package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The people on the sheet, in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository repository, NameTree tree,
            ObjectResponse<List<PersonResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        java.util.Set<String> used = tree.usedElsewhere(id);
        response.send(repository.list(id).stream()
                .map(p -> PersonResponse.from(p, NameTree.clashing(p, used))).toList());
    }
}
