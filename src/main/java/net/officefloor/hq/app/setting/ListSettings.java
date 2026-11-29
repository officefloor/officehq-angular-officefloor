package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the sheet's settings: its clerk limit and the roles set on it (as they stood on the as-of date, when given). */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            SettingRepository repository, ObjectResponse<SettingsResponse> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        response.send(date == null ? SettingsResponse.of(id, repository) : SettingsResponse.asOf(id, repository, date));
    }
}
