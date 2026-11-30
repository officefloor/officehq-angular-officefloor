package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the rates set on each of the sheet's ancestors, nearest first (up to three levels), then,
 * for a cloned sheet, on the sheet it was cloned from and that sheet's own fallbacks: a grade with no rate
 * in force on the sheet falls back on them in turn. An as-of view follows the parent the
 * sheet had on the as-of date (none when it had none then), and gets the ancestors' rates as they stand
 * now (an ancestor's rates are not part of this sheet's history).
 */
public class ListInheritedRates {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            RateRepository repository, SettingRepository settings, ObjectResponse<List<List<RateResponse>>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        List<List<Rate>> levels;
        if (date == null) {
            levels = repository.inherited(id);
        } else {
            String parent = settings.settingAsOf(id, SettingRepository.PARENT, date);
            parent = parent == null ? "" : parent.trim();
            List<String> parents = new ArrayList<>();
            if (!parent.isEmpty() && !parent.equals(id)) {
                parents.add(parent);
                for (String a : SettingRepository.ancestorsOf(repository.jdbc(), parent, SettingRepository.PARENT_LEVELS - 1)) {
                    if (a.equals(id)) break;
                    parents.add(a);
                }
            }
            levels = repository.inherited(id, parents);
        }
        response.send(levels.stream()
                .map(level -> level.stream().map(r -> RateResponse.from(r, repository.logOf(r.sheetId(), null))).toList()).toList());
    }
}
