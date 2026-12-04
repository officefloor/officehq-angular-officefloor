package net.officefloor.hq.app.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/search?q=: every person, over the sheet and every other sheet of its tree, whose
 * name or an alias contains the text (case ignored), with their due-total as their sheet shows it now. The
 * sheet's own people come first in list order, then the other sheets' people by sheet id (each in list order).
 */
public class SearchTree {

    public record Hit(String sheet, String name, String dueTotal, String grade) {
    }

    public void search(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "q", required = false) String q, SettingsStore settings, PersonStore people,
            Rollup rollup, ObjectResponse<List<Hit>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String text = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<String> sheets = new ArrayList<>();
        sheets.add(sheet);
        for (String other : SettingsStore.tree(settings.jdbc(), sheet)) {
            if (!other.equals(sheet)) {
                sheets.add(other);
            }
        }
        List<Hit> hits = new ArrayList<>();
        for (String at : sheets) {
            List<Person> matched = new ArrayList<>();
            for (Person p : people.list(at)) {
                if (matches(p, text)) {
                    matched.add(p);
                }
            }
            if (matched.isEmpty()) {
                continue;
            }
            Rollup.Snapshot snap = rollup.snapshot(at);
            for (Person p : matched) {
                Rollup.Figures f = snap.people().get(p.id());
                hits.add(new Hit(at, p.name(), f == null ? "n/a" : f.dueTotal(), p.grade()));
            }
        }
        response.send(hits);
    }

    private static boolean matches(Person p, String text) {
        if (text.isEmpty() || p.name().toLowerCase(Locale.ROOT).contains(text)) {
            return true;
        }
        if (p.aliases() != null) {
            for (String a : p.aliases()) {
                if (a.toLowerCase(Locale.ROOT).contains(text)) {
                    return true;
                }
            }
        }
        return false;
    }
}
