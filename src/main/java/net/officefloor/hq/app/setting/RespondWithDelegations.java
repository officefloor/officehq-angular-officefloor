package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with every delegation on the sheet, oldest first. */
public class RespondWithDelegations {
    public void respond(@Val ValidDelegation d, SettingRepository repository,
            ObjectResponse<List<DelegationResponse>> response) {
        response.send(repository.delegations(d.sheetId()));
    }
}
