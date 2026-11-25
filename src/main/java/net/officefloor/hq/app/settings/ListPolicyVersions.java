package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/policy-versions: the sheet's policy versions, oldest first. */
public class ListPolicyVersions {
    public void list(@PathVariable("sheetId") String sheetId, SettingsStore store,
            ObjectResponse<List<PolicyVersion>> response) {
        response.send(store.policyVersionDetails(sheetId == null ? "" : sheetId.trim()));
    }
}
