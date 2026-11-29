package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added alias (PERSON_ALIAS_ADDED) in the audit file, once every rule has let it through. */
public class RecordPersonAliasAdded {
    public void record(@Val ValidAlias request, @Val AliasesResponse aliases, Audit audit) {
        audit.record("PERSON_ALIAS_ADDED sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + aliases.name() + " alias=" + aliases.alias());
    }
}
