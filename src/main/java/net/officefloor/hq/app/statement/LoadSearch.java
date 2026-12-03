package net.officefloor.hq.app.statement;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Every person of the sheet and every other sheet of its tree (its topmost ancestor and all that ancestor's
 * descendants) whose name or an alias contains the text (case ignored): the sheet's own people first in list
 * order, then the other sheets' by sheet id, each as "<sheet id> <name> (<grade in force on its sheet's today>) <due-total>".
 */
public class LoadSearch {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, ClaimRepository claims,
            PersonRepository people, Rollup rollup,
            @RequestParam(name = net.officefloor.hq.app.asof.AsOfView.PREVIEW, required = false) String preview,
            net.officefloor.hq.app.asof.AsOfView view, Out<SearchResponse> out) {
        String id = sheetId.trim();
        String text = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> sheets = new ArrayList<>();
        sheets.add(id);
        for (String other : claims.tree(id)) { // sorted by id
            if (!other.equals(id)) {
                sheets.add(other);
            }
        }
        out.set(view.read(id, sheets, null, preview, () -> new SearchResponse(lines(sheets, text, people, rollup))));
    }

    private static List<String> lines(List<String> sheets, String text, PersonRepository people, Rollup rollup) {
        List<String> lines = new ArrayList<>();
        for (String sheet : sheets) {
            Map<Long, Rollup.Figures> figures = rollup.take(sheet).people();
            for (PersonResponse p : people.list(sheet)) {
                if (matches(p, text)) {
                    Rollup.Figures f = figures.get(p.id());
                    lines.add(sheet + " " + p.name() + " (" + p.grade() + ") " + (f == null ? "n/a" : f.dueTotal()));
                }
            }
        }
        return lines;
    }

    private static boolean matches(PersonResponse p, String text) {
        if (p.name().toLowerCase(Locale.ROOT).contains(text)) {
            return true;
        }
        return p.aliases() != null
                && p.aliases().stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).contains(text));
    }
}
