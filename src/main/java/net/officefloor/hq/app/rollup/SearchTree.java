package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Every person, over this sheet and every other sheet of its tree (the root found by following parents, and every
 * sheet below it), whose name or an alias contains the text (case ignored): this sheet's people first in list order,
 * then the other sheets' by sheet id, each named as <name> (<grade in force on its sheet's today>). Read live.
 */
public class SearchTree {
    public void search(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "q", required = false) String q, SettingsRepository settings,
            PersonRepository people, Rollup rollup, ObjectResponse<List<TreeSearchLine>> response) {
        String own = sheetId == null ? "" : sheetId.trim();
        String text = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);

        List<String> order = treeOrder(own, settings);

        List<TreeSearchLine> out = new ArrayList<>();
        for (String id : order) {
            Map<Long, Rollup.Figures> figures = rollup.snapshot(id).people();
            java.time.LocalDate today = settings.today(id);
            for (Person p : people.list(id)) {
                if (!matches(p, text)) {
                    continue;
                }
                Rollup.Figures f = figures.get(p.id());
                BigDecimal due = f == null ? null : f.due();
                out.add(new TreeSearchLine(id, p.name() + " (" + p.gradeOn(today) + ")", due == null ? "n/a" : due.setScale(2).toPlainString()));
            }
        }
        response.send(out);
    }

    /**
     * The sheets of the sheet's tree (the root found by following parents, stopping at a cycle, and every sheet below
     * it): the sheet itself first, then the others by sheet id.
     */
    static List<String> treeOrder(String own, SettingsRepository settings) {
        String root = own;
        Set<String> up = new LinkedHashSet<>();
        up.add(root);
        while (true) {
            String parent = settings.parent(root);
            if (parent == null || parent.isBlank() || !up.add(parent.trim())) {
                break;
            }
            root = parent.trim();
        }
        Set<String> tree = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (tree.add(id)) {
                queue.addAll(settings.children(id));
            }
        }
        tree.addAll(up); // a sheet up a cycle is still part of the tree
        tree.remove(own);
        List<String> order = new ArrayList<>();
        order.add(own);
        order.addAll(tree.stream().sorted().toList());
        return order;
    }

    private static boolean matches(Person p, String text) {
        if (text.isEmpty() || p.name().toLowerCase(Locale.ROOT).contains(text)) {
            return true;
        }
        for (String alias : p.aliases() == null ? List.<String>of() : p.aliases()) {
            if (alias.toLowerCase(Locale.ROOT).contains(text)) {
                return true;
            }
        }
        return false;
    }
}
