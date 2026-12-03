package net.officefloor.hq.app.statement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Every person of the sheet and every other sheet of its tree (its topmost ancestor and all that ancestor's
 * descendants): the sheet's own people first in list order, then the other sheets' by sheet id, each as
 * [sheet id, name, grade in force on its sheet's today, due-total ("n/a" when it has none)].
 */
public class LoadTreeExport {
    public void load(@PathVariable("sheetId") String sheetId, ClaimRepository claims,
            PersonRepository people, Rollup rollup,
            @RequestParam(name = net.officefloor.hq.app.asof.AsOfView.PREVIEW, required = false) String preview,
            net.officefloor.hq.app.asof.AsOfView view, Out<TreeExportResponse> out) {
        String id = sheetId.trim();
        List<String> sheets = new ArrayList<>();
        sheets.add(id);
        for (String other : claims.tree(id)) { // sorted by id
            if (!other.equals(id)) {
                sheets.add(other);
            }
        }
        out.set(view.read(id, sheets, null, preview, () -> new TreeExportResponse(rows(sheets, people, rollup))));
    }

    private static List<List<String>> rows(List<String> sheets, PersonRepository people, Rollup rollup) {
        List<List<String>> rows = new ArrayList<>();
        for (String sheet : sheets) {
            Map<Long, Rollup.Figures> figures = rollup.take(sheet).people();
            for (PersonResponse p : people.list(sheet)) {
                Rollup.Figures f = figures.get(p.id());
                rows.add(List.of(sheet, p.name(), p.grade() == null ? "" : p.grade(),
                        f == null || f.dueTotal() == null ? "n/a" : String.valueOf(f.dueTotal())));
            }
        }
        return rows;
    }
}
