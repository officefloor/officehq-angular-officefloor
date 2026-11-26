package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the activity counted for the sheet. */
public class RespondWithActivity {
    public void respond(@Val Activity activity, ObjectResponse<Activity> response) {
        response.send(activity);
    }
}
