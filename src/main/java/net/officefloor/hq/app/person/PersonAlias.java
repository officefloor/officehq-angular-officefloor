package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One of a person's aliases: another name the person is found by (stored trimmed). Its key, compared
 *  as names are (trimmed and lower-cased), is unique among the names and aliases on the sheet. */
@Embeddable
public class PersonAlias {

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(nullable = false)
    private String alias;

    @Column(name = "alias_key", nullable = false)
    private String aliasKey;

    protected PersonAlias() {
    }

    public PersonAlias(String sheetId, String alias) {
        this.sheetId = sheetId;
        this.alias = alias.trim();
        this.aliasKey = Person.nameKey(alias);
    }

    public String getAlias() {
        return alias;
    }

    public String getAliasKey() {
        return aliasKey;
    }
}
