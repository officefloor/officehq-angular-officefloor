package net.officefloor.hq.app.search;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The people of the sheet and of every other sheet of its tree, one row each as
 * [sheet id, name, grade in force today, due-total]: this sheet's people first in list order, then
 * the other sheets' by sheet id. The front end writes these rows out as CSV.
 */
public class ExportTree {
    public void export(@PathVariable("sheetId") String sheetId, PersonRepository people, Rollup rollup,
            ObjectResponse<List<List<String>>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        List<String> sheets = new ArrayList<>();
        sheets.add(id);
        List<String> others = new ArrayList<>(people.tree(id));
        others.sort(null);
        sheets.addAll(others);
        List<List<String>> rows = new ArrayList<>();
        for (String s : sheets) {
            Rollup.Snapshot snap = rollup.snapshot(s);
            for (PersonResponse p : people.list(s)) {
                Rollup.Figures f = snap.people().get(p.id());
                BigDecimal due = f == null ? null : f.due();
                rows.add(List.of(s, p.name(), String.valueOf(p.grade()),
                        due == null ? "n/a" : due.setScale(2).toPlainString()));
            }
        }
        response.send(rows);
    }
}
