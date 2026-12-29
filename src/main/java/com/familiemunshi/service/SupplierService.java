package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.utils.Util;
import com.familiemunshi.http.dtos.requests.UpdateSupplierRequest;
import com.familiemunshi.http.dtos.requests.UpsertSupplierBankAccountRequest;
import com.familiemunshi.jpa.daos.SupplierBankAccountDao;
import com.familiemunshi.jpa.daos.SupplierDao;
import com.familiemunshi.jpa.daos.SupplierDocumentDao;
import com.familiemunshi.jpa.repositories.SupplierBankAccountRepository;
import com.familiemunshi.jpa.repositories.SupplierDocumentRepository;
import com.familiemunshi.jpa.repositories.SupplierRepository;
import com.familiemunshi.mapper.SupplierMapper;
import com.familiemunshi.service.entities.Supplier;
import com.familiemunshi.service.entities.SupplierBankAccount;
import com.familiemunshi.service.entities.SupplierDocument;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.exceptions.SupplierAlreadyExistsException;
import com.familiemunshi.service.exceptions.SupplierDocumentNameTakenException;
import com.familiemunshi.service.exceptions.SupplierDocumentNotFoundException;
import com.familiemunshi.service.exceptions.SupplierNotFoundException;
import com.familiemunshi.service.filters.FindAllSuppliersFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class SupplierService {

    public static final int DOCUMENT_URL_EXPIRY_MINUTES = 60;

    private final SupplierRepository supplierRepository;
    private final SupplierDocumentRepository documentRepository;
    private final SupplierBankAccountRepository bankAccountRepository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;
    private final FileStorageService fileStorageService;
    private final UserDisplayNameService userDisplayNameService;

    // ------------------------------------------------------------------ CRUD

    /** New factories go to the top of the grid and get the next 7-digit Supplier ID. */
    public Supplier createSupplier(Supplier supplier, UUID actorId) {
        if (supplierRepository.existsByNameIgnoreCase(supplier.name())) {
            throw new SupplierAlreadyExistsException(supplier.name());
        }
        Supplier toSave = supplier
                .withCode(String.valueOf(supplierRepository.nextCode()))
                .withPosition(supplierRepository.minPosition() - 1)
                .withCreatedBy(actorId)
                .withCreatedByName(userDisplayNameService.nameOf(actorId));
        return SupplierMapper.toEntity(supplierRepository.saveAndFlush(SupplierMapper.toDao(toSave)));
    }

    @Transactional(readOnly = true)
    public Page<Supplier> getAllSuppliersByFilter(FindAllSuppliersFilter filter, Pageable pageable) {
        return supplierRepository.findAllByFilters(Util.toSearchPattern(filter.getSearch()), filter.getState(), pageable)
                .map(SupplierMapper::toEntity);
    }

    /** Whole list in grid order, for the supplier grid and every supplier picker. */
    @Transactional(readOnly = true)
    public List<Supplier> getAllSuppliersOrdered() {
        return supplierRepository.findAllByOrderByPositionAscCreatedAtDesc().stream()
                .map(SupplierMapper::toEntity).toList();
    }

    @Transactional(readOnly = true)
    public Supplier getSupplierById(UUID id) {
        return SupplierMapper.toEntity(findSupplierDao(id));
    }

    public Supplier updateSupplier(UUID id, UpdateSupplierRequest r) {
        SupplierDao dao = findSupplierDao(id);

        if (r.getName() != null) {
            String name = r.getName().trim();
            if (name.isEmpty()) throw new BadRequestException("Name is required");
            if (supplierRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
                throw new SupplierAlreadyExistsException(name);
            }
            dao.setName(name);
        }
        text(r.getEmail(), dao::setEmail);
        text(r.getContactNumber(), dao::setContactNumber);
        text(r.getAddress(), dao::setAddress);
        text(r.getAddress1(), dao::setAddress1);
        if (r.getState() != null) dao.setState(r.getState());
        text(r.getCountry(), dao::setCountry);
        text(r.getPortOfOrigin(), dao::setPortOfOrigin);
        text(r.getTypeOfProduct(), dao::setTypeOfProduct);
        text(r.getBusinessPartnerType(), dao::setBusinessPartnerType);
        if (r.getHasPlmAccess() != null) dao.setHasPlmAccess(r.getHasPlmAccess());
        if (r.getIsAgent() != null) dao.setAgent(r.getIsAgent());
        if (r.getIsSupplier() != null) dao.setSupplier(r.getIsSupplier());
        if (r.getCompliant() != null) dao.setCompliant(r.getCompliant());
        text(r.getBranch(), dao::setBranch);
        text(r.getCurrency(), v -> dao.setCurrency(v == null ? null : v.toUpperCase(java.util.Locale.ROOT)));
        if (r.getCommission() != null) dao.setCommission(r.getCommission());
        if (r.getMinOrderQuantity() != null) dao.setMinOrderQuantity(r.getMinOrderQuantity());
        if (r.getMinOrderSurcharge() != null) dao.setMinOrderSurcharge(r.getMinOrderSurcharge());
        text(r.getPaymentTerms(), dao::setPaymentTerms);
        if (r.getVolumeCapacity() != null) dao.setVolumeCapacity(r.getVolumeCapacity());
        text(r.getLeadTime(), dao::setLeadTime);
        if (r.getInitialMoq() != null) dao.setInitialMoq(r.getInitialMoq());
        if (r.getReorderMoq() != null) dao.setReorderMoq(r.getReorderMoq());

        return SupplierMapper.toEntity(supplierRepository.saveAndFlush(dao));
    }

    /** Deletes the supplier, its bank account, documents (rows + files) and comments. */
    public void deleteSupplier(UUID id) {
        SupplierDao dao = findSupplierDao(id);
        List<SupplierDocumentDao> docs = documentRepository.findAllBySupplierIdOrderByPositionAscCreatedAtAsc(id);

        cellCommentService.deleteForOwners(CellCommentOwnerType.SUPPLIER, List.of(id));
        cellCommentService.deleteForOwners(CellCommentOwnerType.SUPPLIER_DOCUMENT,
                docs.stream().map(SupplierDocumentDao::getId).toList());
        attachmentService.deleteForOwners(CellCommentOwnerType.SUPPLIER, List.of(id));
        attachmentService.deleteForOwners(CellCommentOwnerType.SUPPLIER_DOCUMENT,
                docs.stream().map(SupplierDocumentDao::getId).toList());
        documentRepository.deleteAll(docs);
        bankAccountRepository.deleteById(id);
        bankAccountRepository.flush();
        supplierRepository.delete(dao);

        registerDeleteAfterCommit(docs.stream().map(SupplierDocumentDao::getFileKey).toList());
    }

    /** Drag & drop in the grid: positions become 0..n-1 in the given order. */
    public List<Supplier> reorderSuppliers(List<UUID> orderedIds) {
        List<SupplierDao> all = supplierRepository.findAll();
        Map<UUID, SupplierDao> byId = new HashMap<>();
        all.forEach(s -> byId.put(s.getId(), s));
        if (orderedIds.size() != byId.size() || !byId.keySet().equals(new HashSet<>(orderedIds))) {
            throw new BadRequestException("invalidSupplierOrder");
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            byId.get(orderedIds.get(i)).setPosition(i);
        }
        supplierRepository.saveAllAndFlush(all);
        return getAllSuppliersOrdered();
    }

    // ---------------------------------------------------------- Bank account

    @Transactional(readOnly = true)
    public Optional<SupplierBankAccount> getBankAccount(UUID supplierId) {
        requireSupplier(supplierId);
        return bankAccountRepository.findById(supplierId).map(SupplierMapper::toEntity);
    }

    public SupplierBankAccount saveBankAccount(UUID supplierId, UpsertSupplierBankAccountRequest r, UUID actorId) {
        requireSupplier(supplierId);
        SupplierBankAccountDao dao = bankAccountRepository.findById(supplierId)
                .orElseGet(() -> SupplierBankAccountDao.builder().supplierId(supplierId).build());
        dao.setAccountHolder(trimToNull(r.getAccountHolder()));
        dao.setAccountNumber(trimToNull(r.getAccountNumber()));
        dao.setBankNumber(trimToNull(r.getBankNumber()));
        dao.setBankName(trimToNull(r.getBankName()));
        dao.setIban(r.getIban() == null ? null : trimToNull(r.getIban().replace(" ", "").toUpperCase(Locale.ROOT)));
        dao.setSwift(r.getSwift() == null ? null : trimToNull(r.getSwift().toUpperCase(Locale.ROOT)));
        dao.setSavedAt(Instant.now());
        dao.setSavedBy(userDisplayNameService.nameOf(actorId));
        return SupplierMapper.toEntity(bankAccountRepository.saveAndFlush(dao));
    }

    // ------------------------------------------------------------- Documents

    @Transactional(readOnly = true)
    public List<SupplierDocument> getDocuments(UUID supplierId) {
        requireSupplier(supplierId);
        return documentRepository.findAllBySupplierIdOrderByPositionAscCreatedAtAsc(supplierId).stream()
                .map(SupplierMapper::toEntity).toList();
    }

    public SupplierDocument addDocument(UUID supplierId, MultipartFile file, UUID actorId) {
        requireSupplier(supplierId);
        if (file == null || file.isEmpty()) throw new BadRequestException("supplierDocumentRequired");

        String original = Objects.requireNonNullElse(file.getOriginalFilename(), "document").trim();
        String key = fileStorageService.uploadFile(file);
        registerDeleteOnRollback(key);

        SupplierDocumentDao saved = documentRepository.saveAndFlush(SupplierDocumentDao.builder()
                .supplierId(supplierId)
                .fileKey(key)
                .fileName(uniqueName(supplierId, original))
                .contentType(Objects.requireNonNullElse(file.getContentType(), "application/octet-stream"))
                .sizeBytes(file.getSize())
                .position(documentRepository.maxPosition(supplierId) + 1)
                .addedBy(userDisplayNameService.nameOf(actorId))
                .build());
        return SupplierMapper.toEntity(saved);
    }

    public SupplierDocument renameDocument(UUID supplierId, UUID documentId, String name) {
        SupplierDocumentDao dao = findDocumentDao(supplierId, documentId);
        String clean = name.trim();
        if (documentRepository.existsBySupplierIdAndFileNameIgnoreCaseAndIdNot(supplierId, clean, documentId)) {
            throw new SupplierDocumentNameTakenException(clean);
        }
        dao.setFileName(clean);
        return SupplierMapper.toEntity(documentRepository.saveAndFlush(dao));
    }

    public List<SupplierDocument> reorderDocuments(UUID supplierId, List<UUID> orderedIds) {
        requireSupplier(supplierId);
        List<SupplierDocumentDao> docs = documentRepository.findAllBySupplierIdOrderByPositionAscCreatedAtAsc(supplierId);
        Map<UUID, SupplierDocumentDao> byId = new HashMap<>();
        docs.forEach(d -> byId.put(d.getId(), d));
        if (orderedIds.size() != byId.size() || !byId.keySet().equals(new HashSet<>(orderedIds))) {
            throw new BadRequestException("invalidSupplierDocumentOrder");
        }
        for (int i = 0; i < orderedIds.size(); i++) byId.get(orderedIds.get(i)).setPosition(i);
        documentRepository.saveAllAndFlush(docs);
        return getDocuments(supplierId);
    }

    public void deleteDocument(UUID supplierId, UUID documentId) {
        SupplierDocumentDao dao = findDocumentDao(supplierId, documentId);
        cellCommentService.deleteForOwners(CellCommentOwnerType.SUPPLIER_DOCUMENT, List.of(documentId));
        attachmentService.deleteForOwners(CellCommentOwnerType.SUPPLIER_DOCUMENT, List.of(documentId));
        documentRepository.delete(dao);
        registerDeleteAfterCommit(List.of(dao.getFileKey()));
    }

    @Transactional(readOnly = true)
    public SupplierDocument getDocument(UUID supplierId, UUID documentId) {
        return SupplierMapper.toEntity(findDocumentDao(supplierId, documentId));
    }

    /** File body from storage; the caller closes the stream. */
    public java.io.InputStream openDocument(SupplierDocument document) {
        return fileStorageService.downloadFile(document.fileKey());
    }

    public String documentUrl(SupplierDocument document) {
        return fileStorageService.getPresignedUrl(document.fileKey(), DOCUMENT_URL_EXPIRY_MINUTES);
    }

    // --------------------------------------------------------------- Helpers

    private SupplierDao findSupplierDao(UUID id) {
        return supplierRepository.findById(id).orElseThrow(() -> new SupplierNotFoundException(id));
    }

    private void requireSupplier(UUID id) {
        if (!supplierRepository.existsById(id)) throw new SupplierNotFoundException(id);
    }

    private SupplierDocumentDao findDocumentDao(UUID supplierId, UUID documentId) {
        return documentRepository.findByIdAndSupplierId(documentId, supplierId)
                .orElseThrow(() -> new SupplierDocumentNotFoundException(documentId));
    }

    /** "report.pdf" → "report (2).pdf" when the name is taken, like the old local store. */
    private String uniqueName(UUID supplierId, String original) {
        String name = original.isEmpty() ? "document" : original;
        if (!documentRepository.existsBySupplierIdAndFileNameIgnoreCaseAndIdNot(supplierId, name, new UUID(0, 0))) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int n = 2; ; n++) {
            String candidate = base + " (" + n + ")" + ext;
            if (!documentRepository.existsBySupplierIdAndFileNameIgnoreCaseAndIdNot(supplierId, candidate, new UUID(0, 0))) {
                return candidate;
            }
        }
    }

    private static void text(String value, Consumer<String> setter) {
        if (value != null) setter.accept(trimToNull(value));
    }

    private static String trimToNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private void registerDeleteOnRollback(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) safeDeleteFile(key);
            }
        });
    }

    private void registerDeleteAfterCommit(List<String> keys) {
        if (keys.isEmpty() || !TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                keys.forEach(SupplierService.this::safeDeleteFile);
            }
        });
    }

    private void safeDeleteFile(String key) {
        try {
            fileStorageService.deleteFile(key);
        } catch (Exception e) {
            log.error("Failed to delete supplier document file: {}", key, e);
        }
    }
}
