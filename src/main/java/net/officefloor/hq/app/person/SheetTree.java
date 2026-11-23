package net.officefloor.hq.app.person;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/** A sheet's tree: its ancestors (parent, parent's parent, ...) and its descendants (children, their
 *  children, ...), among the sheets that exist. A name or alias may not be used on a sheet when any
 *  other sheet of its tree already uses it as a name or alias. */
@Service
public class SheetTree {

    static final String NAME_IN_TREE = "That name is already in use on a sheet of this sheet's tree.";

    private final SheetRepository sheets;

    private final PersonRepository people;

    public SheetTree(SheetRepository sheets, PersonRepository people) {
        this.sheets = sheets;
        this.people = people;
    }

    /** The ids of the other sheets of {@code sheetId}'s tree: its ancestors, then its descendants. */
    public Set<String> othersOf(String sheetId) {
        Set<String> out = new LinkedHashSet<>();
        String id = sheets.findById(sheetId).map(Sheet::getParent).orElse(null);
        while (id != null && !id.equals(sheetId) && out.add(id)) {
            id = sheets.findById(id).map(Sheet::getParent).orElse(null);
        }
        Set<String> seen = new LinkedHashSet<>();
        seen.add(sheetId);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(sheetId);
        while (!queue.isEmpty()) {
            for (Sheet child : sheets.findByParentOrderByIdAsc(queue.poll())) {
                if (seen.add(child.getId())) {
                    out.add(child.getId());
                    queue.add(child.getId());
                }
            }
        }
        out.remove(sheetId);
        return out;
    }

    /** Whether {@code name} (compared as names are) is a name or alias on another sheet of the tree. */
    public boolean takenInTree(String sheetId, String name) {
        return takenIn(othersOf(sheetId), name);
    }

    /** As {@link #takenInTree(String, String)}, leaving out the sheet {@code except} (the sheet a person
     *  moving into the tree comes from: their own names are on it). */
    public boolean takenInTree(String sheetId, String name, String except) {
        Set<String> others = othersOf(sheetId);
        others.remove(except);
        return takenIn(others, name);
    }

    private boolean takenIn(Set<String> others, String name) {
        for (String other : others) {
            if (people.nameOrAliasTaken(other, name)) {
                return true;
            }
        }
        return false;
    }

    /** Whether any of the person's aliases is used on another sheet of their sheet's tree. */
    public boolean aliasClashes(Person person) {
        Set<String> others = othersOf(person.getSheetId());
        return person.getAliases().stream().anyMatch(a -> takenIn(others, a.getAlias()));
    }

    /** The ids of the people on {@code sheetId} clashing with its tree, as the store holds them now. */
    public List<Long> clashingOn(String sheetId) {
        return clashing(sheetId, people.findBySheetIdOrderByPositionAscIdAsc(sheetId));
    }

    /** The ids of the people on {@code sheetId} whose name or an alias is used on another sheet of its
     *  tree, in the order given. */
    public List<Long> clashing(String sheetId, List<Person> persons) {
        Set<String> others = othersOf(sheetId);
        List<Long> ids = new ArrayList<>();
        if (others.isEmpty()) {
            return ids;
        }
        for (Person p : persons) {
            if (takenIn(others, p.getName()) || p.getAliases().stream().anyMatch(a -> takenIn(others, a.getAlias()))) {
                ids.add(p.getId());
            }
        }
        return ids;
    }
}
