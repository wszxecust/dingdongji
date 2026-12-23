package com.ecust.rights.model;

import java.util.List;

/**
 * 功能菜单实体。
 */
public class Menu extends BaseEntity {
    private String name;
    private String code;
    private Integer parentId;
    private String path;
    private String icon;
    private Integer sortOrder;
    private List<Operation> operations;
    private List<Integer> operationIds;

    public Menu() {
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

    public Integer getParentId() {
        return parentId;
    }

    public void setParentId(Integer parentId) {
        this.parentId = parentId;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public List<Operation> getOperations() {
        return operations;
    }

    public void setOperations(List<Operation> operations) {
        this.operations = operations;
    }

    public List<Integer> getOperationIds() {
        return operationIds;
    }

    public void setOperationIds(List<Integer> operationIds) {
        this.operationIds = operationIds;
    }
}
