package com.ecust.rights.model;

import java.util.List;

/**
 * 角色实体。
 */
public class Role extends BaseEntity {
    private String name;
    private String code;
    private String description;
    private List<Integer> menuOperationIds;

    public Role() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Integer> getMenuOperationIds() {
        return menuOperationIds;
    }

    public void setMenuOperationIds(List<Integer> menuOperationIds) {
        this.menuOperationIds = menuOperationIds;
    }
}
