package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the entry date just saved (SETTING_CHANGED key=entry-date value=<date>, blank when off). */
public class RecordEntryDateChanged {
    public void record(@Val EntryDate from, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=entry-date", "value=" + (from.date() == null ? "" : from.date().toString())));
    }
}
