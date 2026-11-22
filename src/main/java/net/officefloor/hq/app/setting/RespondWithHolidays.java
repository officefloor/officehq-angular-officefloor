package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's holidays, after the one just added. */
public class RespondWithHolidays {
    public void respond(@Val HolidayChange change, SettingsRepository repository, ObjectResponse<List<String>> response) {
        response.send(repository.holidays(change.sheetId()).stream().map(Object::toString).toList());
    }
}
