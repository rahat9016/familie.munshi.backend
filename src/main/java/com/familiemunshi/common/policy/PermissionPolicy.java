
package com.familiemunshi.common.policy;

import com.familiemunshi.service.enums.PermissionCode;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class PermissionPolicy {

    private PermissionPolicy() {
        throw new IllegalStateException(
                "Utility class cannot be instantiated"
        );
    }

    // ========================================
    // PLATFORM SUPER ADMIN PERMISSIONS
    // ========================================

    private static final Set<PermissionCode> PLATFORM =
            EnumSet.of(
                    PermissionCode.BRANCH_CREATE,
                    PermissionCode.BRANCH_READ,
                    PermissionCode.BRANCH_LIST,
                    PermissionCode.BRANCH_UPDATE,
                    PermissionCode.BRANCH_DELETE,

                    PermissionCode.ROLE_CREATE,
                    PermissionCode.ROLE_READ,
                    PermissionCode.ROLE_UPDATE,
                    PermissionCode.ROLE_DELETE,

                    PermissionCode.PERMISSION_READ,
                    PermissionCode.PERMISSION_LIST,
                    PermissionCode.PERMISSION_LIST_TREE,
                    PermissionCode.ROLE_PERMISSION_MANAGE,

                    PermissionCode.PRODUCT_CLASSIFICATION_CREATE,
                    PermissionCode.PRODUCT_CLASSIFICATION_VIEW,
                    PermissionCode.PRODUCT_CLASSIFICATION_UPDATE,
                    PermissionCode.PRODUCT_CLASSIFICATION_DELETE,

                    PermissionCode.BRAND_CREATE,
                    PermissionCode.BRAND_VIEW,
                    PermissionCode.BRAND_LIST_VIEW,
                    PermissionCode.BRAND_UPDATE,
                    PermissionCode.BRAND_DELETE,

                    PermissionCode.COLORWAY_CREATE,
                    PermissionCode.COLORWAY_VIEW,
                    PermissionCode.COLORWAY_LIST_VIEW,
                    PermissionCode.COLORWAY_UPDATE,
                    PermissionCode.COLORWAY_DELETE,

                    PermissionCode.SEASON_CREATE,
                    PermissionCode.SEASON_VIEW,
                    PermissionCode.SEASON_LIST_VIEW,
                    PermissionCode.SEASON_UPDATE,
                    PermissionCode.SEASON_DELETE,

                    PermissionCode.DEPARTMENT_CREATE,
                    PermissionCode.DEPARTMENT_VIEW,
                    PermissionCode.DEPARTMENT_LIST_VIEW,
                    PermissionCode.DEPARTMENT_UPDATE,
                    PermissionCode.DEPARTMENT_DELETE,

                    PermissionCode.CATEGORY_CREATE,
                    PermissionCode.CATEGORY_VIEW,
                    PermissionCode.CATEGORY_LIST_VIEW,
                    PermissionCode.CATEGORY_UPDATE,
                    PermissionCode.CATEGORY_DELETE,

                    PermissionCode.USER_CREATE,
                    PermissionCode.USER_READ,
                    PermissionCode.USER_UPDATE,
                    PermissionCode.USER_DELETE,
                    PermissionCode.USER_ROLE_MANAGE,

                    PermissionCode.USER_ROLE_ASSIGN,
                    PermissionCode.USER_ROLE_REMOVE,

                    // WEBSITE CHAT
                    PermissionCode.CHAT_READ,
                    PermissionCode.CHAT_REPLY,

                    PermissionCode.SUPPLIER_CREATE,
                    PermissionCode.SUPPLIER_VIEW,
                    PermissionCode.SUPPLIER_LIST_VIEW,
                    PermissionCode.SUPPLIER_UPDATE,
                    PermissionCode.SUPPLIER_DELETE,
                    PermissionCode.SUPPLIER_BANK_VIEW,
                    PermissionCode.SUPPLIER_BANK_UPDATE,

                    PermissionCode.SIZE_CHART_VIEW,
                    PermissionCode.SIZE_CHART_CREATE,
                    PermissionCode.SIZE_CHART_UPDATE,
                    PermissionCode.SIZE_CHART_DELETE,

                    PermissionCode.CARE_LABEL_VIEW,
                    PermissionCode.CARE_LABEL_CREATE,
                    PermissionCode.CARE_LABEL_UPDATE,
                    PermissionCode.CARE_LABEL_DELETE,

                    PermissionCode.PLAYBOOK_VIEW,
                    PermissionCode.PLAYBOOK_CREATE,
                    PermissionCode.PLAYBOOK_UPDATE,
                    PermissionCode.PLAYBOOK_DELETE,

                    PermissionCode.MATERIAL_VIEW,
                    PermissionCode.MATERIAL_CREATE,
                    PermissionCode.MATERIAL_UPDATE,
                    PermissionCode.MATERIAL_DELETE,

                    PermissionCode.STYLE_VIEW,
                    PermissionCode.STYLE_CREATE,
                    PermissionCode.STYLE_UPDATE,
                    PermissionCode.STYLE_DELETE,

                    PermissionCode.DOCUMENT_VIEW,
                    PermissionCode.DOCUMENT_CREATE,
                    PermissionCode.DOCUMENT_UPDATE,
                    PermissionCode.DOCUMENT_DELETE,

                    PermissionCode.BOX_VIEW,
                    PermissionCode.BOX_CREATE,
                    PermissionCode.BOX_UPDATE,
                    PermissionCode.BOX_DELETE,

                    PermissionCode.REPORT_VIEW,

                    PermissionCode.CAREER_VIEW,
                    PermissionCode.CAREER_CREATE,
                    PermissionCode.CAREER_UPDATE,
                    PermissionCode.CAREER_DELETE,

                    PermissionCode.CMS_VIEW,
                    PermissionCode.CMS_CREATE,
                    PermissionCode.CMS_UPDATE,
                    PermissionCode.CMS_DELETE,

                    PermissionCode.ORDER_READ,
                    PermissionCode.ORDER_UPDATE,

                    PermissionCode.COUPON_VIEW,
                    PermissionCode.COUPON_CREATE,
                    PermissionCode.COUPON_UPDATE,
                    PermissionCode.COUPON_DELETE,

                    PermissionCode.AUDIT_VIEW,
                    PermissionCode.DATA_BACKUP
            ); // PLM-PLATFORM-END

    // ========================================
    // DEFAULT BRANCH ADMIN PERMISSIONS
    // ========================================

    private static final Set<PermissionCode> BRANCH =
            EnumSet.of(
                    // BRANCH MANAGEMENT
                    PermissionCode.BRANCH_READ,
                    PermissionCode.BRANCH_UPDATE,

                    // USER MANAGEMENT
                    PermissionCode.USER_CREATE,
                    PermissionCode.USER_READ,
                    PermissionCode.USER_UPDATE,
                    PermissionCode.USER_DELETE,
                    PermissionCode.USER_ROLE_MANAGE,

                    // ROLE MANAGEMENT
                    PermissionCode.ROLE_CREATE,
                    PermissionCode.ROLE_READ,
                    PermissionCode.ROLE_UPDATE,
                    PermissionCode.ROLE_DELETE,

                    // PERMISSION MANAGEMENT
                    PermissionCode.PERMISSION_READ,
                    PermissionCode.ROLE_PERMISSION_MANAGE,

                    // PRODUCT MANAGEMENT
                    PermissionCode.PRODUCT_CREATE,
                    PermissionCode.PRODUCT_READ,
                    PermissionCode.PRODUCT_UPDATE,
                    PermissionCode.PRODUCT_DELETE,

                    // SALES MANAGEMENT
                    PermissionCode.SALE_CREATE,
                    PermissionCode.SALE_READ,
                    PermissionCode.SALE_UPDATE,
                    PermissionCode.SALE_DELETE,
                    PermissionCode.SALE_REFUND,

                    // ORDER MANAGEMENT
                    PermissionCode.ORDER_CREATE,
                    PermissionCode.ORDER_READ,
                    PermissionCode.ORDER_UPDATE,
                    PermissionCode.ORDER_CANCEL
            );

    // ========================================
    // GET PLATFORM PERMISSION CODES
    // ========================================

    public static List<String> getPlatformPermissions() {
        return PLATFORM.stream()
                .map(PermissionCode::getCode)
                .sorted()
                .toList();
    }

    // ========================================
    // GET BRANCH PERMISSION CODES
    // ========================================

    public static List<String> getBranchPermissions() {
        return BRANCH.stream()
                .map(PermissionCode::getCode)
                .sorted()
                .toList();
    }

    // ========================================
    // CHECK PLATFORM PERMISSION
    // ========================================

    public static boolean isPlatformPermission(String code) {
        return PermissionCode.isSuppoerted(code)
                && PLATFORM.contains(
                PermissionCode.fromCode(code)
        );
    }

    // ========================================
    // CHECK BRANCH PERMISSION
    // ========================================

    public static boolean isBranchPermission(String code) {
        return PermissionCode.isSuppoerted(code)
                && BRANCH.contains(
                PermissionCode.fromCode(code)
        );
    }
}
