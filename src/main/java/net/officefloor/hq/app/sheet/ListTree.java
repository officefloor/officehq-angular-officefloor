package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the other sheets of the sheet's tree, among the sheets that exist: its ancestors and its
 * descendants, each once, the sheet itself never, ordered by sheet id.
 */
public class ListTree {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository people, SheetRepository sheets,
            ObjectResponse<List<SheetResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<String> ids = new ArrayList<>(people.treeOf(id));
        ids.sort(null);
        List<SheetResponse> out = new ArrayList<>();
        for (String other : ids) out.add(SheetResponse.of(other, sheets));
        response.send(out);
    }
}
