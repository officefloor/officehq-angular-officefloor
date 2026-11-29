package net.officefloor.hq.app.rate;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the rates set on each of the sheet's ancestors, nearest first (up to three levels): a
 * grade with no rate in force on the sheet falls back on them. An as-of view follows the parent the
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
            levels = new ArrayList<>();
            if (!parent.isEmpty() && !parent.equals(id)) {
                levels.add(repository.list(parent));
                for (List<Rate> level : repository.inherited(parent)) {
                    if (levels.size() >= SettingRepository.PARENT_LEVELS) break;
                    levels.add(level);
                }
            }
        }
        response.send(levels.stream()
                .map(level -> level.stream().map(r -> RateResponse.from(r, repository.logOf(r.sheetId(), null))).toList()).toList());
    }
}
