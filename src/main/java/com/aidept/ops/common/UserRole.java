package com.aidept.ops.common;

public enum UserRole {
    BOSS("老板/超级管理员"),
    ADMIN("管理员"),
    STAFF("普通员工");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean canWriteBusiness() {
        return this == BOSS || this == ADMIN;
    }

    public boolean canManageUsers() {
        return this == BOSS;
    }
}
