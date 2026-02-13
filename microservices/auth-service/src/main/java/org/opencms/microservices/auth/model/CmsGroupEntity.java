package org.opencms.microservices.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_groups")
public class CmsGroupEntity {

    @Id
    @Column(name = "group_id", length = 36)
    private String groupId;

    @Column(name = "parent_group_id", length = 36)
    private String parentGroupId;

    @Column(name = "group_name", nullable = false, unique = true, length = 128)
    private String groupName;

    @Column(name = "group_description", length = 255)
    private String groupDescription;

    @Column(name = "group_flags")
    private Integer flags;

    @Column(name = "group_ou", length = 128)
    private String organizationalUnit;

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getParentGroupId() {
        return parentGroupId;
    }

    public void setParentGroupId(String parentGroupId) {
        this.parentGroupId = parentGroupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getGroupDescription() {
        return groupDescription;
    }

    public void setGroupDescription(String groupDescription) {
        this.groupDescription = groupDescription;
    }

    public Integer getFlags() {
        return flags;
    }

    public void setFlags(Integer flags) {
        this.flags = flags;
    }

    public String getOrganizationalUnit() {
        return organizationalUnit;
    }

    public void setOrganizationalUnit(String organizationalUnit) {
        this.organizationalUnit = organizationalUnit;
    }
}
