package com.ecust.rights.model;

/**
 * 用户-角色关联实体。
 */
public class UserRole extends BaseEntity {
    private Integer userId;
    private Integer roleId;

    public UserRole() {
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public Integer getRoleId() {
        return roleId;
    }

    public void setRoleId(Integer roleId) {
        this.roleId = roleId;
    }
}
