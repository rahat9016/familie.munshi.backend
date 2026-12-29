package com.familiemunshi.service.enums;

import com.familiemunshi.common.exceptions.BadRequestException;
import lombok.Getter;

import java.util.Arrays;

/**
 * Which row a cell comment or attachment belongs to. Each owner type names
 * the permissions needed to read / write on it, so the generic comment and
 * attachment APIs enforce the same rules as the owner itself.
 */
@Getter
public enum CellCommentOwnerType {
    SUPPLIER(PermissionCode.SUPPLIER_VIEW, PermissionCode.SUPPLIER_UPDATE),
    SUPPLIER_DOCUMENT(PermissionCode.SUPPLIER_VIEW, PermissionCode.SUPPLIER_UPDATE),
    SIZE(PermissionCode.SIZE_CHART_VIEW, PermissionCode.SIZE_CHART_UPDATE),
    SIZE_RANGE(PermissionCode.SIZE_CHART_VIEW, PermissionCode.SIZE_CHART_UPDATE),
    POM(PermissionCode.SIZE_CHART_VIEW, PermissionCode.SIZE_CHART_UPDATE),
    SIZE_CHART_TEMPLATE(PermissionCode.SIZE_CHART_VIEW, PermissionCode.SIZE_CHART_UPDATE),
    CARE_LABEL(PermissionCode.CARE_LABEL_VIEW, PermissionCode.CARE_LABEL_UPDATE),
    CARE_GENERAL_INFO(PermissionCode.CARE_LABEL_VIEW, PermissionCode.CARE_LABEL_UPDATE),
    TIME_SCHEDULE(PermissionCode.PLAYBOOK_VIEW, PermissionCode.PLAYBOOK_UPDATE),
    PLAYBOOK_OPTION(PermissionCode.PLAYBOOK_VIEW, PermissionCode.PLAYBOOK_UPDATE),
    MATERIAL(PermissionCode.MATERIAL_VIEW, PermissionCode.MATERIAL_UPDATE),
    MATERIAL_CLASS(PermissionCode.MATERIAL_VIEW, PermissionCode.MATERIAL_UPDATE),
    MATERIAL_SUB_CLASS(PermissionCode.MATERIAL_VIEW, PermissionCode.MATERIAL_UPDATE),
    COLORWAY(PermissionCode.COLORWAY_VIEW, PermissionCode.COLORWAY_UPDATE),
    STYLE(PermissionCode.STYLE_VIEW, PermissionCode.STYLE_UPDATE),
    DOCUMENT(PermissionCode.DOCUMENT_VIEW, PermissionCode.DOCUMENT_UPDATE);

    private final PermissionCode viewPermission;
    private final PermissionCode updatePermission;

    CellCommentOwnerType(PermissionCode viewPermission, PermissionCode updatePermission) {
        this.viewPermission = viewPermission;
        this.updatePermission = updatePermission;
    }

    public static CellCommentOwnerType from(String value) {
        if (value == null) throw new BadRequestException("invalidCellCommentOwnerType", "null");
        String v = value.trim().replace('-', '_');
        return Arrays.stream(values())
                .filter(t -> t.name().equalsIgnoreCase(v))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("invalidCellCommentOwnerType", value));
    }
}
