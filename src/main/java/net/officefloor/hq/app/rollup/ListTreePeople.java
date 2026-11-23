package net.officefloor.hq.app.rollup;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Every person of the sheet's tree: this sheet's people first in list order, then the other sheets' by sheet id,
 * each with the grade in force on its sheet's today and its due-total. Read live.
 */
public class ListTreePeople {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository settings, PersonRepository people,
            Rollup rollup, ObjectResponse<List<TreePersonLine>> response) {
        String own = sheetId == null ? "" : sheetId.trim();
        List<TreePersonLine> out = new ArrayList<>();
        for (String id : SearchTree.treeOrder(own, settings)) {
            Map<Long, Rollup.Figures> figures = rollup.snapshot(id).people();
            java.time.LocalDate today = settings.today(id);
            for (Person p : people.list(id)) {
                Rollup.Figures f = figures.get(p.id());
                BigDecimal due = f == null ? null : f.due();
                out.add(new TreePersonLine(id, p.name(), String.valueOf(p.gradeOn(today)),
                        due == null ? "n/a" : due.setScale(2).toPlainString()));
            }
        }
        response.send(out);
    }
}
