package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's delegations, after the one just made. */
public class RespondWithDelegations {
    public void respond(@Val DelegationChange change, SettingsRepository repository,
            ObjectResponse<List<DelegationResponse>> response) {
        response.send(repository.delegations(change.sheetId()));
    }
}
