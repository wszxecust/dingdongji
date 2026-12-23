package com.ecust.rights.model;

/**
 * 菜单-操作关联实体。
 */
public class MenuOperation extends BaseEntity {
    private Integer menuId;
    private Integer operationId;

    public MenuOperation() {
    }

    public Integer getMenuId() {
        return menuId;
    }

    public void setMenuId(Integer menuId) {
        this.menuId = menuId;
    }

    public Integer getOperationId() {
        return operationId;
    }

    public void setOperationId(Integer operationId) {
        this.operationId = operationId;
    }
}
