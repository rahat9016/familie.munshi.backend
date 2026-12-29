package com.familiemunshi.http.controllers;

import com.familiemunshi.common.utils.FileDownloads;
import com.familiemunshi.http.dtos.requests.*;
import com.familiemunshi.http.dtos.responses.PaginatedResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.http.dtos.responses.SupplierResponse;
import com.familiemunshi.http.dtos.responses.SupplierResponse.BankAccountResponse;
import com.familiemunshi.http.dtos.responses.SupplierResponse.DocumentResponse;
import com.familiemunshi.service.CellCommentService;
import com.familiemunshi.service.PermissionAuthorizationService;
import com.familiemunshi.service.SupplierService;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.entities.Supplier;
import com.familiemunshi.service.entities.SupplierDocument;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.enums.PermissionCode;
import com.familiemunshi.service.filters.FindAllSuppliersFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Supplier Management", description = "Factories / suppliers, their bank details and documents")
@RestController
@RequestMapping(API_BASE + SUPPLIERS)
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;
    private final CellCommentService cellCommentService;
    private final PermissionAuthorizationService permissionAuthorizationService;

    // ------------------------------------------------------------------ CRUD

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_CREATE')")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create a factory (name + email). Supplier ID is generated.", responses = {
            @ApiResponse(responseCode = "201", description = "Supplier created."),
            @ApiResponse(responseCode = "400", description = "Invalid input."),
            @ApiResponse(responseCode = "409", description = "Name already exists.")
    })
    public ResponseEntity<SuccessResponse<SupplierResponse>> create(
            Authentication authentication, @Valid @RequestBody CreateSupplierRequest request) {
        Supplier created = supplierService.createSupplier(request.toEntity(), actor(authentication));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Supplier created successfully", SupplierResponse.of(created, null, List.of(), Map.of())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_LIST_VIEW')")
    @GetMapping
    @Operation(summary = "List suppliers (paged, grid order).")
    public ResponseEntity<PaginatedResponse<SupplierResponse>> list(
            @Valid @ParameterObject FindAllSuppliersFilter filter,
            @Parameter(example = "1") @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(example = "20") @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.asc("position"), Sort.Order.desc("createdAt")));
        Page<Supplier> result = supplierService.getAllSuppliersByFilter(filter, pageable);
        return ResponseEntity.ok(PaginatedResponse.of("Suppliers retrieved successfully", result,
                toListResponses(result.getContent())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_LIST_VIEW')")
    @GetMapping(ALL)
    @Operation(summary = "All suppliers in grid order, with row comments (supplier grid and pickers).")
    public ResponseEntity<SuccessResponse<List<SupplierResponse>>> all() {
        return ResponseEntity.ok(SuccessResponse.of("Suppliers retrieved successfully",
                toListResponses(supplierService.getAllSuppliersOrdered())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_VIEW')")
    @GetMapping(ID)
    @Operation(summary = "Supplier with documents; bank details only with SUPPLIER_BANK_VIEW.", responses = {
            @ApiResponse(responseCode = "200", description = "Supplier retrieved."),
            @ApiResponse(responseCode = "404", description = "Supplier not found.")
    })
    public ResponseEntity<SuccessResponse<SupplierResponse>> get(Authentication authentication, @PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Supplier retrieved successfully", toDetail(authentication, id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @PatchMapping(value = ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update supplier fields. Null fields are kept.", responses = {
            @ApiResponse(responseCode = "200", description = "Supplier updated."),
            @ApiResponse(responseCode = "404", description = "Supplier not found."),
            @ApiResponse(responseCode = "409", description = "Name already exists.")
    })
    public ResponseEntity<SuccessResponse<SupplierResponse>> update(
            Authentication authentication, @PathVariable UUID id, @Valid @RequestBody UpdateSupplierRequest request) {
        supplierService.updateSupplier(id, request);
        return ResponseEntity.ok(SuccessResponse.of("Supplier updated successfully", toDetail(authentication, id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_DELETE')")
    @DeleteMapping(ID)
    @Operation(summary = "Delete a supplier with its bank details, documents and comments.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        supplierService.deleteSupplier(id);
        return ResponseEntity.ok(SuccessResponse.of("Supplier deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @PutMapping(value = ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save the grid row order (every supplier id once).")
    public ResponseEntity<SuccessResponse<List<SupplierResponse>>> reorder(@Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Suppliers reordered successfully",
                toListResponses(supplierService.reorderSuppliers(request.getIds()))));
    }

    // ---------------------------------------------------------- Bank account

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_BANK_VIEW')")
    @GetMapping(ID + BANK_ACCOUNT)
    @Operation(summary = "Bank details of a supplier (data null when none saved).")
    public ResponseEntity<SuccessResponse<BankAccountResponse>> getBankAccount(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Bank account retrieved successfully",
                supplierService.getBankAccount(id).map(BankAccountResponse::of).orElse(null)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_BANK_UPDATE')")
    @PutMapping(value = ID + BANK_ACCOUNT, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save bank details (account number and IBAN are stored encrypted).")
    public ResponseEntity<SuccessResponse<BankAccountResponse>> saveBankAccount(
            Authentication authentication, @PathVariable UUID id,
            @Valid @RequestBody UpsertSupplierBankAccountRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Bank account saved successfully",
                BankAccountResponse.of(supplierService.saveBankAccount(id, request, actor(authentication)))));
    }

    // ------------------------------------------------------------- Documents

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_VIEW')")
    @GetMapping(ID + DOCUMENTS)
    @Operation(summary = "Documents of a supplier with short-lived download URLs.")
    public ResponseEntity<SuccessResponse<List<DocumentResponse>>> documents(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Documents retrieved successfully",
                toDocumentResponses(supplierService.getDocuments(id))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @PostMapping(value = ID + DOCUMENTS, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload one document (pdf, images, office, csv, txt; max 50 MB).", responses = {
            @ApiResponse(responseCode = "201", description = "Document added."),
            @ApiResponse(responseCode = "400", description = "Missing, too large or not allowed file type.")
    })
    public ResponseEntity<SuccessResponse<DocumentResponse>> addDocument(
            Authentication authentication, @PathVariable UUID id, @RequestPart("file") MultipartFile file) {
        SupplierDocument doc = supplierService.addDocument(id, file, actor(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Document added successfully",
                DocumentResponse.of(doc, supplierService.documentUrl(doc), Map.of())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_VIEW')")
    @GetMapping(ID + DOCUMENTS + DOCUMENT_ID + CONTENT)
    @Operation(summary = "Stream a document's file body (for the in-page reader and downloads).")
    public ResponseEntity<InputStreamResource> documentContent(@PathVariable UUID id, @PathVariable UUID documentId) {
        SupplierDocument doc = supplierService.getDocument(id, documentId);
        return FileDownloads.attachment(doc.fileName(), doc.contentType(), doc.sizeBytes(),
                supplierService.openDocument(doc));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @PatchMapping(value = ID + DOCUMENTS + DOCUMENT_ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename a document.")
    public ResponseEntity<SuccessResponse<DocumentResponse>> renameDocument(
            @PathVariable UUID id, @PathVariable UUID documentId,
            @Valid @RequestBody RenameSupplierDocumentRequest request) {
        SupplierDocument doc = supplierService.renameDocument(id, documentId, request.getName());
        return ResponseEntity.ok(SuccessResponse.of("Document renamed successfully",
                toDocumentResponses(List.of(doc)).getFirst()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @PutMapping(value = ID + DOCUMENTS + ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save document order (every document id once).")
    public ResponseEntity<SuccessResponse<List<DocumentResponse>>> reorderDocuments(
            @PathVariable UUID id, @Valid @RequestBody ReorderRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Documents reordered successfully",
                toDocumentResponses(supplierService.reorderDocuments(id, request.getIds()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'SUPPLIER_UPDATE')")
    @DeleteMapping(ID + DOCUMENTS + DOCUMENT_ID)
    @Operation(summary = "Delete a document and its file.")
    public ResponseEntity<SuccessResponse<Void>> deleteDocument(@PathVariable UUID id, @PathVariable UUID documentId) {
        supplierService.deleteDocument(id, documentId);
        return ResponseEntity.ok(SuccessResponse.of("Document deleted successfully", null));
    }

    // --------------------------------------------------------------- Helpers

    private SupplierResponse toDetail(Authentication authentication, UUID id) {
        Supplier supplier = supplierService.getSupplierById(id);
        boolean bankView = permissionAuthorizationService.hasPermission(
                authentication, PermissionCode.SUPPLIER_BANK_VIEW.getCode());
        Map<String, CellComment> comments = cellCommentService
                .forOwners(CellCommentOwnerType.SUPPLIER, List.of(id)).getOrDefault(id, Map.of());
        return SupplierResponse.of(
                supplier,
                bankView ? supplierService.getBankAccount(id).orElse(null) : null,
                toDocumentResponses(supplierService.getDocuments(id)),
                comments);
    }

    private List<SupplierResponse> toListResponses(List<Supplier> suppliers) {
        Map<UUID, Map<String, CellComment>> comments = cellCommentService.forOwners(
                CellCommentOwnerType.SUPPLIER, suppliers.stream().map(Supplier::id).toList());
        return suppliers.stream()
                .map(s -> SupplierResponse.of(s, null, List.of(), comments.getOrDefault(s.id(), Map.of())))
                .toList();
    }

    private List<DocumentResponse> toDocumentResponses(List<SupplierDocument> docs) {
        Map<UUID, Map<String, CellComment>> comments = cellCommentService.forOwners(
                CellCommentOwnerType.SUPPLIER_DOCUMENT, docs.stream().map(SupplierDocument::id).toList());
        return docs.stream()
                .map(d -> DocumentResponse.of(d, supplierService.documentUrl(d), comments.getOrDefault(d.id(), Map.of())))
                .toList();
    }

    private static UUID actor(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
