package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The roles assigned on the sheet. */
public class ListRoles {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<RoleResponse>> response) {
        response.send(repository.roles(sheetId == null ? "" : sheetId.trim()));
    }
}
