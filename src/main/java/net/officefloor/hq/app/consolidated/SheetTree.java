package net.officefloor.hq.app.consolidated;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.settings.SettingsStore;

/** The tree of sheets below a sheet, by their parent links (kept outside the sheets' history). */
public final class SheetTree {
    private SheetTree() {
    }

    /** The sheet's descendants: the sheets naming it as their parent, and theirs in turn. */
    public static List<String> descendants(SettingsStore settings, String sheet) {
        Set<String> seen = new LinkedHashSet<>();
        seen.add(sheet);
        Deque<String> todo = new ArrayDeque<>();
        todo.add(sheet);
        List<String> found = new ArrayList<>();
        while (!todo.isEmpty()) {
            String at = todo.poll();
            List<String> children = settings.jdbc().queryForList(
                    "SELECT id FROM sheet WHERE parent = ? ORDER BY id", String.class, at);
            for (String child : children) {
                if (!seen.add(child)) {
                    continue;
                }
                todo.add(child);
                found.add(child);
            }
        }
        return found;
    }
}
