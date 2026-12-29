package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.service.StorageCleanup;
import com.familiemunshi.jpa.daos.PlmFileDao;
import com.familiemunshi.jpa.repositories.PlmFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Files addressed by an id the client made (e.g. "IMG-M3X2-AB12CD"): the
 * screens keep only that id inside their JSON and load the bytes on demand.
 * PUT replaces the bytes; the old object is removed after commit.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PlmFileService {

    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_.:-]{1,120}$");

    private final PlmFileRepository files;
    private final FileStorageService fileStorageService;
    private final StorageCleanup storageCleanup;

    public PlmFileDao put(String id, MultipartFile file, UUID actorId) {
        requireId(id);
        if (file == null || file.isEmpty()) throw new BadRequestException("plmFileRequired");
        String key = fileStorageService.uploadFile(file);
        storageCleanup.deleteOnRollback(key);
        PlmFileDao dao = files.findById(id).orElseGet(() -> PlmFileDao.builder().id(id).createdBy(actorId).build());
        if (dao.getFileKey() != null) storageCleanup.deleteAfterCommit(dao.getFileKey());
        dao.setFileKey(key);
        dao.setContentType(file.getContentType() == null ? "application/octet-stream" : file.getContentType());
        dao.setSizeBytes(file.getSize());
        return files.saveAndFlush(dao);
    }

    @Transactional(readOnly = true)
    public PlmFileDao get(String id) {
        requireId(id);
        return files.findById(id).orElseThrow(() -> new ResourceNotFoundException("plmFileNotFound", id));
    }

    public InputStream open(PlmFileDao dao) {
        return fileStorageService.downloadFile(dao.getFileKey());
    }

    public void delete(String id) {
        requireId(id);
        files.findById(id).ifPresent(dao -> {
            files.delete(dao);
            storageCleanup.deleteAfterCommit(dao.getFileKey());
        });
    }

    private static void requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw new BadRequestException("invalidPlmFileId", id);
    }
}
