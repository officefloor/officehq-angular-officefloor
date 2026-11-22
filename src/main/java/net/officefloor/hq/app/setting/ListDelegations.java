package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The delegations of the steward role made on the sheet, in the order they were made. */
public class ListDelegations {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<DelegationResponse>> response) {
        response.send(repository.delegations(sheetId == null ? "" : sheetId.trim()));
    }
}
