package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Lists every person of the sheet named by the path and of the other sheets of its tree (its topmost ancestor and all
 * that one's descendants, those that exist): this sheet's people first in list order, then the other sheets' by sheet
 * id, each sheet's in its list order. Each row is the sheet id, the name, the grade and the due-total as that sheet
 * shows it. Writes nothing.
 */
public class LoadTreePeople {

    public void load(@PathVariable("sheetId") String sheetId, SheetRepository repository, Out<TreePeople> result)
            throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        List<List<String>> rows = new ArrayList<>();
        addPeople(rows, repository.find(id));
        List<String> others = new ArrayList<>();
        for (String s : repository.wholeTree(id)) {
            if (!s.equals(id) && !others.contains(s) && repository.today(s) != null) {
                others.add(s);
            }
        }
        Collections.sort(others);
        for (String s : others) {
            addPeople(rows, repository.find(s));
        }
        result.set(new TreePeople(rows));
    }

    private static void addPeople(List<List<String>> rows, Sheet sheet) {
        if (sheet == null) {
            return;
        }
        for (Person p : sheet.people()) {
            rows.add(java.util.Arrays.asList(sheet.id(), p.name(), p.grade(), p.dueTotal()));
        }
    }
}
