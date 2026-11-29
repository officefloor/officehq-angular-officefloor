package net.officefloor.hq.app.person;

import java.util.List;

/** A person's aliases after one is added: the person's id and name, the alias added, and all their aliases. */
public record AliasesResponse(long personId, String name, String alias, List<String> aliases) {
}
