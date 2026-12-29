package com.familiemunshi.common.component;

import com.familiemunshi.common.configs.FileStorageProperties;
import com.familiemunshi.common.exceptions.StorageException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class StorageFileSupport {

    // Allowed public storage directories
    public static final String BRANCH_LOGOS = "branches/logos";
    public static final String BRAND_LOGOS = "brands/logos";
    public static final String COLORWAY_IMAGES = "colorways/images";
    public static final String COMPANY_LOGOS = "company/logos";
    public static final String PRODUCT_CLASSIFICATION_ICONS = "product-classifications/icons";
    public static final String PRODUCT_IMAGES = "products/images";
    public static final String USER_PROFILE_PICTURES = "users/profile-pictures";
    public static final String PLM_IMAGES = "plm/images";
    public static final String CMS_IMAGES = "cms/images";

    private static final Set<String> PUBLIC_DIRECTORIES = Set.of(
            BRANCH_LOGOS,
            BRAND_LOGOS,
            COLORWAY_IMAGES,
            COMPANY_LOGOS,
            PRODUCT_CLASSIFICATION_ICONS,
            PRODUCT_IMAGES,
            USER_PROFILE_PICTURES,
            PLM_IMAGES,
            CMS_IMAGES
    );

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp"
    );

    // SVG is only accepted for icons, after ValidationUtil.validateIcon.
    private static final Set<String> ICON_EXTENSIONS = Set.of(
            "svg", "jpg", "jpeg", "png", "webp"
    );

    private final FileStorageProperties properties;

    public void validate(MultipartFile file) {
        validate(file, properties.getAllowedExtensions());
    }

    private void validate(
            MultipartFile file,
            Collection<String> allowedExtensions
    ) {

        if (file == null || file.isEmpty()) {
            throw new StorageException("File cannot be empty");
        }

        if (file.getSize() > properties.getMaxSizeBytes()) {
            throw new StorageException(
                    "File exceeds maximum permitted size"
            );
        }

        String filename = file.getOriginalFilename();

        if (filename == null || !filename.contains(".")) {
            throw new StorageException(
                    "File extension is required"
            );
        }

        String extension = extensionOf(filename);

        if (!allowedExtensions.contains(extension)) {
            throw new StorageException(
                    "File extension is not allowed: " + extension
            );
        }
    }

    public String privateKey(MultipartFile file) {

        validate(file);

        return "private/"
                + UUID.randomUUID()
                + "."
                + extensionOf(
                Objects.requireNonNull(file.getOriginalFilename())
        );
    }

    public String publicKey(
            MultipartFile file,
            String directory
    ) {

        if (directory == null || !PUBLIC_DIRECTORIES.contains(directory)) {
            throw new StorageException(
                    "Invalid public storage directory: " + directory
            );
        }

        Set<String> allowedExtensions =
                PRODUCT_CLASSIFICATION_ICONS.equals(directory)
                        ? ICON_EXTENSIONS
                        : IMAGE_EXTENSIONS;

        validate(file, allowedExtensions);

        String extension = extensionOf(
                Objects.requireNonNull(file.getOriginalFilename())
        );

        return "public/"
                + directory
                + "/"
                + UUID.randomUUID()
                + "."
                + extension;
    }

    private String extensionOf(String filename) {

        return filename.substring(
                filename.lastIndexOf(".") + 1
        ).toLowerCase(Locale.ROOT);
    }
}
