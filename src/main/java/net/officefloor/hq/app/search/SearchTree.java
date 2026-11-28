package net.officefloor.hq.app.search;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The people of the sheet and of every other sheet of its tree whose name or an alias contains the
 * text (case ignored), one line each as "&lt;sheet id&gt; &lt;name&gt; (&lt;grade in force today&gt;) &lt;due-total&gt;": this sheet's
 * people first in list order, then the other sheets' by sheet id.
 */
public class SearchTree {
    public void search(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "text", required = false) String text, PersonRepository people, Rollup rollup,
            ObjectResponse<List<String>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String needle = text == null ? "" : text.toLowerCase(Locale.ROOT);
        List<String> sheets = new ArrayList<>();
        sheets.add(id);
        List<String> others = new ArrayList<>(people.tree(id));
        others.sort(null);
        sheets.addAll(others);
        List<String> lines = new ArrayList<>();
        for (String s : sheets) {
            Rollup.Snapshot snap = rollup.snapshot(s);
            for (PersonResponse p : people.list(s)) {
                if (!matches(p, needle)) continue;
                Rollup.Figures f = snap.people().get(p.id());
                BigDecimal due = f == null ? null : f.due();
                lines.add(s + " " + p.name() + " (" + p.grade() + ") " + (due == null ? "n/a" : due.setScale(2).toPlainString()));
            }
        }
        response.send(lines);
    }

    private static boolean matches(PersonResponse p, String needle) {
        if (p.name().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (p.aliases() != null)
            for (String a : p.aliases())
                if (a.toLowerCase(Locale.ROOT).contains(needle)) return true;
        return false;
    }
}
