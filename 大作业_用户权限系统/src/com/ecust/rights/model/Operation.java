package com.ecust.rights.model;

/**
 * 操作（按钮）实体。
 */
public class Operation extends BaseEntity {
    private String name;
    private String code;
    private String description;

    public Operation() {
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
}
