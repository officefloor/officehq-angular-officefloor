package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's holidays (yyyy-mm-dd), by date. */
public class ListHolidays {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<String>> response) {
        response.send(repository.holidays(sheetId == null ? "" : sheetId.trim()).stream().map(Object::toString).toList());
    }
}
