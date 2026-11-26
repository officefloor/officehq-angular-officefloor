package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Searches the sheet named by the path and every other sheet of its tree (its topmost ancestor and all that one's
 * descendants, those that exist) for the people whose name or an alias contains the text (case ignored; blank finds
 * everyone). This sheet's people come first in list order, then the other sheets' people by sheet id, each sheet's in
 * its list order. Each is one line: the sheet id, the name and the due-total as that sheet shows it. Writes nothing.
 */
public class LoadTreeSearch {

    public void load(@PathVariable("sheetId") String sheetId, @RequestParam(value = "text", required = false) String text,
            SheetRepository repository, Out<TreeSearch> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        String key = text == null ? "" : text.toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        addMatches(lines, repository.find(id), key);
        List<String> others = new ArrayList<>();
        for (String s : repository.wholeTree(id)) {
            if (!s.equals(id) && !others.contains(s) && repository.today(s) != null) {
                others.add(s);
            }
        }
        java.util.Collections.sort(others);
        for (String s : others) {
            addMatches(lines, repository.find(s), key);
        }
        result.set(new TreeSearch(lines));
    }

    private static void addMatches(List<String> lines, Sheet sheet, String key) {
        if (sheet == null) {
            return;
        }
        for (Person p : sheet.people()) {
            if (matches(p, key)) {
                lines.add(sheet.id() + " " + p.name() + " (" + p.grade() + ") " + p.dueTotal());
            }
        }
    }

    private static boolean matches(Person p, String key) {
        if (p.name().toLowerCase(Locale.ROOT).contains(key)) {
            return true;
        }
        for (String alias : p.aliases() == null ? List.<String>of() : p.aliases()) {
            if (alias.toLowerCase(Locale.ROOT).contains(key)) {
                return true;
            }
        }
        return false;
    }
}
