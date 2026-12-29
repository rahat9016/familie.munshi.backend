package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.service.StorageCleanup;
import com.familiemunshi.common.utils.FileNames;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.jpa.daos.AttachmentDao;
import com.familiemunshi.jpa.repositories.AttachmentRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/** Files attached to any PLM row (owner type + owner id). */
@Service
@Transactional
@RequiredArgsConstructor
public class AttachmentService {

    private final AttachmentRepository repository;
    private final FileStorageService fileStorageService;
    private final StorageCleanup storageCleanup;
    private final PlmOwnerRegistry ownerRegistry;
    private final UserDisplayNameService userDisplayNameService;

    @Transactional(readOnly = true)
    public List<AttachmentDao> list(CellCommentOwnerType type, UUID ownerId) {
        ownerRegistry.requireOwner(type, ownerId);
        return repository.findAllByOwnerTypeAndOwnerIdOrderByPositionAscCreatedAtAsc(type, ownerId);
    }

    /** ownerId → attachments, for list endpoints of the owning module. */
    @Transactional(readOnly = true)
    public Map<UUID, List<AttachmentDao>> forOwners(CellCommentOwnerType type, Collection<UUID> ownerIds) {
        if (ownerIds.isEmpty()) return Map.of();
        return repository.findAllByOwnerTypeAndOwnerIdInOrderByPositionAscCreatedAtAsc(type, ownerIds).stream()
                .collect(Collectors.groupingBy(AttachmentDao::getOwnerId, LinkedHashMap::new, Collectors.toList()));
    }

    /**
     * Stores one file. With `revise`, a file of the same name becomes its next
     * version (description and position kept); otherwise the name gets " (2)".
     */
    public AttachmentDao add(CellCommentOwnerType type, UUID ownerId, MultipartFile file, boolean revise, UUID actorId) {
        ownerRegistry.requireOwner(type, ownerId);
        if (file == null || file.isEmpty()) throw new BadRequestException("attachmentFileRequired");

        String name = FileNames.clean(file.getOriginalFilename());
        List<AttachmentDao> existing = repository.findAllByOwnerTypeAndOwnerIdOrderByPositionAscCreatedAtAsc(type, ownerId);
        String key = fileStorageService.uploadFile(file);
        storageCleanup.deleteOnRollback(key);
        String contentType = Objects.requireNonNullElse(file.getContentType(), "application/octet-stream");
        String actor = userDisplayNameService.nameOf(actorId);

        Optional<AttachmentDao> sameName = existing.stream().filter(a -> a.getFileName().equalsIgnoreCase(name)).findFirst();
        if (revise && sameName.isPresent()) {
            AttachmentDao dao = sameName.get();
            storageCleanup.deleteAfterCommit(dao.getFileKey());
            dao.setFileKey(key);
            dao.setFileName(name);
            dao.setContentType(contentType);
            dao.setSizeBytes(file.getSize());
            dao.setVersion(dao.getVersion() + 1);
            dao.setAddedBy(actor);
            return repository.saveAndFlush(dao);
        }

        Set<String> taken = existing.stream().map(a -> a.getFileName().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        return repository.saveAndFlush(AttachmentDao.builder()
                .ownerType(type).ownerId(ownerId)
                .fileKey(key).fileName(FileNames.unique(name, FileNames.takenIn(taken)))
                .contentType(contentType).sizeBytes(file.getSize())
                .position(repository.maxPosition(type, ownerId) + 1)
                .addedBy(actor)
                .build());
    }

    public AttachmentDao update(CellCommentOwnerType type, UUID ownerId, UUID id, String name, String description) {
        AttachmentDao dao = find(type, ownerId, id);
        if (name != null) {
            String clean = FileNames.clean(name);
            boolean taken = repository.findAllByOwnerTypeAndOwnerIdOrderByPositionAscCreatedAtAsc(type, ownerId).stream()
                    .anyMatch(a -> !a.getId().equals(id) && a.getFileName().equalsIgnoreCase(clean));
            if (taken) throw new ConflictException("attachmentNameTaken", new Object[]{clean});
            dao.setFileName(clean);
        }
        if (description != null) dao.setDescription(description.trim());
        return repository.saveAndFlush(dao);
    }

    public List<AttachmentDao> reorder(CellCommentOwnerType type, UUID ownerId, List<UUID> ids) {
        List<AttachmentDao> rows = list(type, ownerId);
        Positions.apply(rows, ids, AttachmentDao::getId, AttachmentDao::setPosition, "invalidAttachmentOrder");
        repository.saveAllAndFlush(rows);
        return list(type, ownerId);
    }

    public void delete(CellCommentOwnerType type, UUID ownerId, UUID id) {
        AttachmentDao dao = find(type, ownerId, id);
        repository.delete(dao);
        storageCleanup.deleteAfterCommit(dao.getFileKey());
    }

    /** Owners call this when they delete rows (attachments have no FK). */
    public void deleteForOwners(CellCommentOwnerType type, Collection<UUID> ownerIds) {
        if (ownerIds.isEmpty()) return;
        List<AttachmentDao> rows = repository.findAllByOwnerTypeAndOwnerIdInOrderByPositionAscCreatedAtAsc(type, ownerIds);
        repository.deleteAll(rows);
        storageCleanup.deleteAfterCommit(rows.stream().map(AttachmentDao::getFileKey).toList());
    }

    @Transactional(readOnly = true)
    public AttachmentDao get(CellCommentOwnerType type, UUID ownerId, UUID id) {
        return find(type, ownerId, id);
    }

    public InputStream open(AttachmentDao dao) {
        return fileStorageService.downloadFile(dao.getFileKey());
    }

    private AttachmentDao find(CellCommentOwnerType type, UUID ownerId, UUID id) {
        return repository.findByIdAndOwnerTypeAndOwnerId(id, type, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("attachmentNotFound", id));
    }
}
