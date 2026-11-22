package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's void reasons, in the order added. */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<String>> response) {
        response.send(repository.voidReasons(sheetId == null ? "" : sheetId.trim()));
    }
}
