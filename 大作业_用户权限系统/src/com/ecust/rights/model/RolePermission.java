package com.ecust.rights.model;

/**
 * 角色-菜单操作权限关联实体。
 */
public class RolePermission extends BaseEntity {
    private Integer roleId;
    private Integer menuOperationId;

    public RolePermission() {
    }

    public Integer getRoleId() {
        return roleId;
    }

    public void setRoleId(Integer roleId) {
        this.roleId = roleId;
    }

    public Integer getMenuOperationId() {
        return menuOperationId;
    }

    public void setMenuOperationId(Integer menuOperationId) {
        this.menuOperationId = menuOperationId;
    }
}
