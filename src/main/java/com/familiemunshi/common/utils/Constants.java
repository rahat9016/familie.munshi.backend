package com.familiemunshi.common.utils;

public class Constants {
    public static final String APP_NAME = "Familie Munshi API";

    // API VERSIONING
    public static final String API = "/api";
    public static final String API_VERSION = "/v1";
    public static final String PUBLIC = "/public";
    public static final String API_BASE = API + API_VERSION;

    // AUTHENTICATION
    public static final String AUTH = "/auth";
    public static final String LOGIN = "/login";
    public static final String SIGNUP = "/signup";
    public static final String REFRESH_TOKEN = "/refresh-token";
    public static final String LOGOUT = "/logout";
    public static final String GOOGLE = "/google";

    // USERS
    public static final String USERS = "/users";

    // SYSTEM ROLES
    public static final String SYSTEM = "/system";
    // ROLES
    public static final String ROLES = "/roles";

    public static final String ID = "/{id}";
    public static final String BRANCH_ID = "/{branchId}";
    public static final String USER_ID = "/{userId}";
    public static final String ROLE_ID = "/{roleId}";

    // PERMISSIONS
    public static final String PERMISSIONS = "/permissions";

    // BRANCHES
    public static final String BRANCHES = "/branches";

    // BRANDS
    public static final String BRANDS = "/brands";

    // COLORWAYS
    public static final String COLORWAYS = "/colorways";
    public static final String COLORWAY_IMAGES = "/{id}/images";
    public static final String COLORWAY_IMAGE_ID = "/{id}/images/{imageId}";
    public static final String COLORWAY_IMAGES_ORDER = "/{id}/images/order";
    public static final String DEFAULT_COLOR_STANDARD = "PANTONE";

    // SEASONS
    public static final String SEASONS = "/seasons";

    // DEPARTMENTS / CATEGORIES
    public static final String DEPARTMENTS = "/departments";
    public static final String CATEGORIES = "/categories";

    public static final String PRODUCT_CLASSIFICATIONS = "/product-classifications";
    public static final String PRODUCT_CLASSIFICATION_TREE = "/tree";
    public static final String PRODUCT_CLASSIFICATION_GROUP_ID = "/{groupId}";
    public static final String PRODUCT_CLASSIFICATION_ROOTS = "/roots";
    public static final String PRODUCT_CLASSIFICATION_CHILDREN = "/children";
    public static final String PRODUCT_CLASSIFICATION_BY_LEVEL = "/by-level";
    public static final String PRODUCT_CLASSIFICATION_LEVEL = "/{level}";


    // PLM: SUPPLIERS
    public static final String SUPPLIERS = "/suppliers";
    public static final String ALL = "/all";
    public static final String ORDER = "/order";
    public static final String BANK_ACCOUNT = "/bank-account";
    public static final String DOCUMENTS = "/documents";
    public static final String DOCUMENT_ID = "/{documentId}";
    public static final String CONTENT = "/content";

    // PLM: generic grid cell comments, attachments and images
    public static final String CELL_COMMENTS = "/cell-comments";
    public static final String ATTACHMENTS = "/attachments";
    public static final String PLM_IMAGES = "/plm-images";
    public static final String DUPLICATE = "/duplicate";

    // PLM: size library
    public static final String SIZES = "/sizes";
    public static final String SIZE_RANGES = "/size-ranges";
    public static final String POMS = "/poms";
    public static final String SIZE_CHART_TEMPLATES = "/size-chart-templates";

    public static final String CARE_LABELS = "/care-labels";

    public static final String CARE_GENERAL_INFOS = "/care-general-infos";

    public static final String CARE_LANGUAGES = "/care-languages";

    public static final String TIME_SCHEDULES = "/time-schedules";

    public static final String PLAYBOOK_OPTIONS = "/playbook-options";

    public static final String MATERIALS = "/materials";

    public static final String MATERIAL_CLASSES = "/material-classes";

    public static final String MATERIAL_SUB_CLASSES = "/material-sub-classes";

    public static final String STYLES = "/styles";

    public static final String STYLE_SECTIONS = "/style-sections";

    public static final String PLM_FILES = "/plm-files";

    public static final String BRANCH_BOXES = "/branch-boxes";

    public static final String STOCK_MOVES = "/stock-moves";

    public static final String STYLE_STOCK = "/style-stock";

    public static final String PUBLISHED_STYLES = "/published-styles";

    /** Website endpoints anyone may call (see SecurityConfig). */
    public static final String PUBLIC_SHOP = "/public";

    public static final String TEAMWEAR_ORDERS = "/teamwear-orders";

    public static final String REPORTS = "/reports";

    public static final String STYLE_COLORWAYS = "/style-colorways";

    public static final String PEOPLE = "/people";

    public static final String CANVAS_UPLOADS = "/canvas-uploads";

    public static final String ADDRESSES = "/addresses";

    public static final String CAREERS = "/careers";

    public static final String CAREER_APPLICANTS = "/career-applicants";

    public static final String CMS_IMAGES = "/cms-images";

    public static final String HERO_BANNERS = "/hero-banners";

    public static final String MEDIA = "/media";

    public static final String BANNER_DESIGNS = "/banner-designs";

    public static final String SHOP_ORDERS = "/shop-orders";

    public static final String SHOP_ORDER_RETURNS = "/shop-order-returns";

    public static final String COUPONS = "/coupons";

    public static final String CUSTOMER_LISTS = "/me/lists";

    public static final String AUDIT_LOG = "/audit-log";

    public static final String BROWSER_DATA_BACKUPS = "/browser-data-backups";

    /**
     * Every authenticated PLM resource root. SecurityConfig opens "root" and
     * "root/**" to authenticated users; @PreAuthorize does the fine-grained check.
     * Add new module roots here.
     */
    public static final String[] PLM_ROOTS = {
            SUPPLIERS, CELL_COMMENTS, ATTACHMENTS, PLM_IMAGES, SIZES, SIZE_RANGES, POMS,
            SIZE_CHART_TEMPLATES, CARE_LABELS, CARE_GENERAL_INFOS, CARE_LANGUAGES, TIME_SCHEDULES,
            PLAYBOOK_OPTIONS, MATERIALS, MATERIAL_CLASSES, MATERIAL_SUB_CLASSES, STYLES,
            STYLE_SECTIONS, PLM_FILES, BRANCH_BOXES, STOCK_MOVES, STYLE_STOCK, PUBLISHED_STYLES,
            TEAMWEAR_ORDERS, DOCUMENTS, REPORTS, STYLE_COLORWAYS, PEOPLE, CANVAS_UPLOADS, ADDRESSES,
            CAREERS, CAREER_APPLICANTS, CMS_IMAGES, HERO_BANNERS, MEDIA, BANNER_DESIGNS, SHOP_ORDERS,
            SHOP_ORDER_RETURNS, COUPONS, CUSTOMER_LISTS, AUDIT_LOG, BROWSER_DATA_BACKUPS
    };

    // NOTIFICATIONS
    public static final String NOTIFICATIONS = "/notifications";
    public static final String WEBSOCKET = "/ws";
    public static final String NOTIFICATION_QUEUE = "/queue/notifications";

    // CHAT
    public static final String CHAT = "/chat";
    public static final String STAFF = "/staff";
    public static final String CONVERSATIONS = "/conversations";
    public static final String MESSAGES = "/messages";
    public static final String CHAT_QUEUE = "/queue/chat";
    public static final String CHAT_TOKEN_HEADER = "X-Chat-Token";

    // Swagger & Actuator
    public static final String SWAGGER_UI = "/swagger-ui/**";
    public static final String API_DOCS = "/v3/api-docs/**";
}
