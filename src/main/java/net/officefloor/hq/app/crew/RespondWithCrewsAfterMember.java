package net.officefloor.hq.app.crew;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's crews, after the member just added. */
public class RespondWithCrewsAfterMember {
    public void respond(@Val CrewMemberChange change, CrewRepository crews, ObjectResponse<List<Crew>> response) {
        response.send(crews.list(change.sheetId()));
    }
}
