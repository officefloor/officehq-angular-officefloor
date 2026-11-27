package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The tree export: every person (retired included) of the sheet and of every other sheet of its tree (its ancestors
 * and descendants), one row per person as {@code [sheet id, name, grade today, due-total]} (blank grade when none,
 * n/a due-total when none). The sheet's people come first in list order, then the other sheets' (sheets by id, each in
 * list order). Read as the sheets stand now; nothing is saved and nothing is audited.
 */
public class ExportTreePeople {

    public void export(@PathVariable("sheetId") String sheetId, SheetStore store,
            ObjectResponse<TreePeopleResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        List<List<String>> rows = new ArrayList<>();
        if (store.exists(id)) {
            add(rows, id, store);
        }
        for (String other : new TreeSet<>(store.treeSheets(id))) {
            add(rows, other, store);
        }
        response.send(new TreePeopleResponse(rows));
    }

    private static void add(List<List<String>> rows, String id, SheetStore store) {
        for (PersonResponse p : store.people(id, store.rates(id), store.today(id))) {
            rows.add(List.of(id, p.name(), p.grade() == null ? "" : p.grade(),
                    p.dueTotal() == null ? "n/a" : p.dueTotal()));
        }
    }
}
