package net.officefloor.hq.app.consolidated;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The figures of the sheet's descendants, added up (see {@link ConsolidatedResponse}). */
public class ListConsolidated {
    public void list(@PathVariable("sheetId") String sheetId, SettingRepository settings, PersonRepository people,
            Rollup rollup, ObjectResponse<ConsolidatedResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> todo = new ArrayDeque<>(settings.children(id));
        int count = 0;
        BigDecimal due = BigDecimal.ZERO.setScale(2);
        BigDecimal overdue = BigDecimal.ZERO.setScale(2);
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            count += people.list(s).size();
            Rollup.Snapshot snap = rollup.snapshot(s);
            due = due.add(snap.dueTotal());
            overdue = overdue.add(snap.overdueTotal());
            todo.addAll(settings.children(s));
        }
        Rollup.Snapshot self = rollup.snapshot(id);
        response.send(new ConsolidatedResponse(count, due.setScale(2).toPlainString(), overdue.setScale(2).toPlainString(),
                people.list(id).size(), self.dueTotal().setScale(2).toPlainString(),
                self.overdueTotal().setScale(2).toPlainString()));
    }
}
