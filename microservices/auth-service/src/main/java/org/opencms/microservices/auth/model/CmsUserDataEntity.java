package org.opencms.microservices.auth.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "cms_userdata")
@IdClass(CmsUserDataEntity.UserDataKey.class)
public class CmsUserDataEntity {

    @Id
    @Column(name = "user_id", length = 36)
    private String userId;

    @Id
    @Column(name = "data_key", length = 255)
    private String dataKey;

    @Column(name = "data_value", columnDefinition = "TEXT")
    private String dataValue;

    @Column(name = "data_type")
    private Integer dataType;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getDataKey() {
        return dataKey;
    }

    public void setDataKey(String dataKey) {
        this.dataKey = dataKey;
    }

    public String getDataValue() {
        return dataValue;
    }

    public void setDataValue(String dataValue) {
        this.dataValue = dataValue;
    }

    public Integer getDataType() {
        return dataType;
    }

    public void setDataType(Integer dataType) {
        this.dataType = dataType;
    }

    public static class UserDataKey implements Serializable {
        private String userId;
        private String dataKey;

        public UserDataKey() {
        }

        public UserDataKey(String userId, String dataKey) {
            this.userId = userId;
            this.dataKey = dataKey;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            UserDataKey that = (UserDataKey) o;
            return Objects.equals(userId, that.userId) && Objects.equals(dataKey, that.dataKey);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, dataKey);
        }
    }
}
