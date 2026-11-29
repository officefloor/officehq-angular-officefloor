package net.officefloor.hq.app.setting;

import java.util.List;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's policy versions, oldest first, each with how many claims it is the policy version of. */
public class ListPolicyVersions {
    public void list(@PathVariable("sheetId") String sheetId, SettingRepository settings,
            ObjectResponse<List<SettingRepository.PolicyVersion>> response) throws InvalidSheetException {
        response.send(settings.policyVersions(SheetIds.id(sheetId)));
    }
}
