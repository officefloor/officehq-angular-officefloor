package net.officefloor.hq.app.sheet;

import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Refuses any change to the sheet sent from a screen showing it as of a date, by a user whose role on it is viewer,
 *  or to an archived sheet, before anything is read or written. */
public class AuthorizeChange {
    public void authorize(@PathVariable("sheetId") String sheetId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user,
            @HttpHeaderParameter(AuthorizeNotAsOf.AS_OF_HEADER) String asOf, SheetRepository repository)
            throws ViewerRefusedException, SheetArchivedException, AsOfRefusedException {
        AuthorizeNotAsOf.check(asOf);
        if (sheetId != null && repository.isViewer(sheetId.trim(), user)) {
            throw new ViewerRefusedException();
        }
        if (sheetId != null && repository.isArchived(sheetId.trim())) {
            throw new SheetArchivedException();
        }
    }
}
