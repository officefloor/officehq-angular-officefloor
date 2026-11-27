package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The tree search: over the sheet and every other sheet of its tree (its ancestors and descendants), every person
 * (retired included) whose name or one of whose aliases contains the text (case and surrounding spaces ignored; blank
 * matches everyone), one line per person as {@code <sheet id> <name> (<grade today>) <due-total>} (n/a when they have none). The
 * sheet's people come first in list order, then the other sheets' (sheets by id, each in list order). Read as the
 * sheets stand now; nothing is saved and nothing is audited.
 */
public class SearchTree {

    public void search(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "text", required = false) String text, SheetStore store,
            ObjectResponse<SearchResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String want = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        if (store.exists(id)) {
            add(lines, id, store, want);
        }
        for (String other : new TreeSet<>(store.treeSheets(id))) {
            add(lines, other, store, want);
        }
        response.send(new SearchResponse(lines));
    }

    private static void add(List<String> lines, String id, SheetStore store, String want) {
        for (PersonResponse p : store.people(id, store.rates(id), store.today(id))) {
            if (matches(p, want)) {
                lines.add(id + " " + p.name() + (p.grade() == null ? "" : " (" + p.grade() + ")") + " " + (p.dueTotal() == null ? "n/a" : p.dueTotal()));
            }
        }
    }

    private static boolean matches(PersonResponse p, String want) {
        if (want.isEmpty() || p.name().toLowerCase(Locale.ROOT).contains(want)) {
            return true;
        }
        return p.aliases() != null && p.aliases().stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).contains(want));
    }
}
