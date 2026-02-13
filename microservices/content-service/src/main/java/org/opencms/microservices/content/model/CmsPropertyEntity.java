package org.opencms.microservices.content.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_offline_properties")
public class CmsPropertyEntity {

    @Id
    @Column(name = "property_id", length = 36)
    private String propertyId;

    @Column(name = "propertydef_id", length = 36)
    private String propertyDefId;

    @Column(name = "property_mapping_id", length = 36)
    private String propertyMappingId;

    @Column(name = "property_mapping_type")
    private Integer propertyMappingType;

    @Column(name = "property_value", length = 2048)
    private String propertyValue;

    public String getPropertyId() { return propertyId; }
    public void setPropertyId(String propertyId) { this.propertyId = propertyId; }
    public String getPropertyDefId() { return propertyDefId; }
    public void setPropertyDefId(String propertyDefId) { this.propertyDefId = propertyDefId; }
    public String getPropertyMappingId() { return propertyMappingId; }
    public void setPropertyMappingId(String propertyMappingId) { this.propertyMappingId = propertyMappingId; }
    public Integer getPropertyMappingType() { return propertyMappingType; }
    public void setPropertyMappingType(Integer propertyMappingType) { this.propertyMappingType = propertyMappingType; }
    public String getPropertyValue() { return propertyValue; }
    public void setPropertyValue(String propertyValue) { this.propertyValue = propertyValue; }
}
