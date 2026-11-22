package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's void reasons, after the one just added. */
public class RespondWithVoidReasons {
    public void respond(@Val VoidReasonChange change, SettingsRepository repository, ObjectResponse<List<String>> response) {
        response.send(repository.voidReasons(change.sheetId()));
    }
}
