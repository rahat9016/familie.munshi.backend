package com.familiemunshi.service.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Getter
public enum PermissionCode {
    // ROLE MANAGEMENT
    ROLE_CREATE("ROLE_CREATE", "ROLE", "Create roles"),
    ROLE_READ("ROLE_READ", "ROLE", "View roles"),
    ROLE_UPDATE("ROLE_UPDATE", "ROLE", "Update roles"),
    ROLE_DELETE("ROLE_DELETE", "ROLE", "Delete roles"),


    // USER ROLE MANAGEMENT
    USER_ROLE_ASSIGN("USER_ROLE_ASSIGN", "USER", "Assign roles to users"),
    USER_ROLE_REMOVE("USER_ROLE_REMOVE", "USER", "Remove roles from users"),

    // PERMISSION MANAGEMENT
    PERMISSION_READ("PERMISSION_READ", "PERMISSION", "View permissions"),
    PERMISSION_LIST("PERMISSION_LIST", "PERMISSION", "List permissions"),
    PERMISSION_LIST_TREE("PERMISSION_LIST_TREE", "PERMISSION", "View permissions in tree format"),
    ROLE_PERMISSION_MANAGE("ROLE_PERMISSION_MANAGE", "PERMISSION", "Manage role permissions"),

    // USER MANAGEMENT
    USER_CREATE("USER_CREATE", "USER", "Create users"),
    USER_READ("USER_READ", "USER", "View users"),
    USER_UPDATE("USER_UPDATE", "USER", "Update users"),
    USER_DELETE("USER_DELETE", "USER", "Delete users"),
    USER_ROLE_MANAGE("USER_ROLE_MANAGE", "USER", "Manage user role assignments"),

    // BRANCH MANAGEMENT
    BRANCH_CREATE("BRANCH_CREATE", "BRANCH", "Create branches"),
    BRANCH_READ("BRANCH_READ", "BRANCH", "View branches"),
    BRANCH_UPDATE("BRANCH_UPDATE", "BRANCH", "Update branches"),
    BRANCH_DELETE("BRANCH_DELETE", "BRANCH", "Delete branches"),
    BRANCH_LIST("BRANCH_LIST", "BRANCH", "List branches"),

    PRODUCT_CLASSIFICATION_CREATE("PRODUCT_CLASSIFICATION_CREATE", "PRODUCT_CLASSIFICATION", "Create product classifications"),
    PRODUCT_CLASSIFICATION_VIEW("PRODUCT_CLASSIFICATION_VIEW", "PRODUCT_CLASSIFICATION", "View product classifications"),
    PRODUCT_CLASSIFICATION_UPDATE("PRODUCT_CLASSIFICATION_UPDATE", "PRODUCT_CLASSIFICATION", "Update product classifications"),
    PRODUCT_CLASSIFICATION_DELETE("PRODUCT_CLASSIFICATION_DELETE", "PRODUCT_CLASSIFICATION", "Delete product classifications"),

    // BRAND MANAGEMENT
    BRAND_CREATE("BRAND_CREATE", "BRAND", "Create brands"),
    BRAND_VIEW("BRAND_VIEW", "BRAND", "View a brand"),
    BRAND_LIST_VIEW("BRAND_LIST_VIEW", "BRAND", "List brands"),
    BRAND_UPDATE("BRAND_UPDATE", "BRAND", "Update brands"),
    BRAND_DELETE("BRAND_DELETE", "BRAND", "Delete brands"),

    // COLORWAY MANAGEMENT
    COLORWAY_CREATE("COLORWAY_CREATE", "COLORWAY", "Create colorways"),
    COLORWAY_VIEW("COLORWAY_VIEW", "COLORWAY", "View a colorway"),
    COLORWAY_LIST_VIEW("COLORWAY_LIST_VIEW", "COLORWAY", "List colorways"),
    COLORWAY_UPDATE("COLORWAY_UPDATE", "COLORWAY", "Update colorways"),
    COLORWAY_DELETE("COLORWAY_DELETE", "COLORWAY", "Delete colorways"),

    // SEASON MANAGEMENT
    SEASON_CREATE("SEASON_CREATE", "SEASON", "Create seasons"),
    SEASON_VIEW("SEASON_VIEW", "SEASON", "View a season"),
    SEASON_LIST_VIEW("SEASON_LIST_VIEW", "SEASON", "List seasons"),
    SEASON_UPDATE("SEASON_UPDATE", "SEASON", "Update seasons"),
    SEASON_DELETE("SEASON_DELETE", "SEASON", "Delete seasons"),

    // DEPARTMENT MANAGEMENT
    DEPARTMENT_CREATE("DEPARTMENT_CREATE", "DEPARTMENT", "Create departments"),
    DEPARTMENT_VIEW("DEPARTMENT_VIEW", "DEPARTMENT", "View a department"),
    DEPARTMENT_LIST_VIEW("DEPARTMENT_LIST_VIEW", "DEPARTMENT", "List departments"),
    DEPARTMENT_UPDATE("DEPARTMENT_UPDATE", "DEPARTMENT", "Update departments"),
    DEPARTMENT_DELETE("DEPARTMENT_DELETE", "DEPARTMENT", "Delete departments"),

    // CATEGORY MANAGEMENT
    CATEGORY_CREATE("CATEGORY_CREATE", "CATEGORY", "Create categories"),
    CATEGORY_VIEW("CATEGORY_VIEW", "CATEGORY", "View a category"),
    CATEGORY_LIST_VIEW("CATEGORY_LIST_VIEW", "CATEGORY", "List categories"),
    CATEGORY_UPDATE("CATEGORY_UPDATE", "CATEGORY", "Update categories"),
    CATEGORY_DELETE("CATEGORY_DELETE", "CATEGORY", "Delete categories"),

    // PRODUCT MANAGEMENT
    PRODUCT_CREATE("PRODUCT_CREATE", "PRODUCT", "Create products"),
    PRODUCT_READ("PRODUCT_READ", "PRODUCT", "View products"),
    PRODUCT_UPDATE("PRODUCT_UPDATE", "PRODUCT", "Update products"),
    PRODUCT_DELETE("PRODUCT_DELETE", "PRODUCT", "Delete products"),

    // SALES MANAGEMENT
    SALE_CREATE("SALE_CREATE", "SALE", "Create sales"),
    SALE_READ("SALE_READ", "SALE", "View sales"),
    SALE_UPDATE("SALE_UPDATE", "SALE", "Update sales"),
    SALE_DELETE("SALE_DELETE", "SALE", "Delete sales"),
    SALE_REFUND("SALE_REFUND", "SALE", "Refund sales"),

    // ORDER MANAGEMENT
    ORDER_CREATE("ORDER_CREATE", "ORDER", "Create orders"),
    ORDER_READ("ORDER_READ", "ORDER", "View orders"),
    ORDER_UPDATE("ORDER_UPDATE", "ORDER", "Update orders"),
    ORDER_CANCEL("ORDER_CANCEL", "ORDER", "Cancel orders"),

    // WEBSITE CHAT
    CHAT_READ("CHAT_READ", "CHAT", "View website chats"),
    CHAT_REPLY("CHAT_REPLY", "CHAT", "Reply to and close website chats");

    private final String code;
    private final String module;
    private final String description;

    PermissionCode(String code, String module, String description) {
        this.code = code;
        this.module = module;
        this.description = description;
    }

    /**
     * Returns the PermissionCode corresponding to the given code.
     *
     * @param code the permission code
     * @return the corresponding PermissionCode
     * @throws IllegalArgumentException if the code is invalid
     */
    public static PermissionCode fromCode(String code) {
        Objects.requireNonNull(code, "Permission code cannot be null");
        return Arrays.stream(PermissionCode.values()).filter(permission -> permission.getCode().equalsIgnoreCase(code)).findFirst().orElseThrow(() -> new IllegalArgumentException("Invalid permission code: " + code));
    }

    /**antigra
     * Returns a list of all supported permission codes.
     *
     * @return a list of supported permission codes
     */
    public static List<String> getSupportedPermissions() {
        return Stream.of(PermissionCode.values()).map(PermissionCode::getCode).toList();
    }

    /**
     * Checks if a given permission code is supported.
     *
     * @param code the permission code to check
     * @return true if the code is supported, false otherwise
     */
    public static boolean isSuppoerted(String code) {
        return code != null && Stream.of(PermissionCode.values()).anyMatch(permission -> permission.getCode().equalsIgnoreCase(code));
    }
}
