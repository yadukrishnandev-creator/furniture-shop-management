package com.furnitureshop.purchase;

import com.furnitureshop.material.Material;
import com.furnitureshop.material.MaterialRepository;
import com.furnitureshop.user.User;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PurchaseReceiptService {

    private final PurchaseService purchaseService;
    private final PurchaseRepository purchaseRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final PurchaseReceiptRepository receiptRepository;
    private final PurchaseReceiptItemRepository receiptItemRepository;
    private final MaterialRepository materialRepository;
    private final EntityManager entityManager;

    public PurchaseReceiptService(
            PurchaseService purchaseService,
            PurchaseRepository purchaseRepository,
            PurchaseItemRepository purchaseItemRepository,
            PurchaseReceiptRepository receiptRepository,
            PurchaseReceiptItemRepository receiptItemRepository,
            MaterialRepository materialRepository,
            EntityManager entityManager
    ) {
        this.purchaseService = purchaseService;
        this.purchaseRepository = purchaseRepository;
        this.purchaseItemRepository = purchaseItemRepository;
        this.receiptRepository = receiptRepository;
        this.receiptItemRepository = receiptItemRepository;
        this.materialRepository = materialRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public PurchaseReceiptResponse receive(
            Long purchaseId,
            ReceivePurchaseRequest request,
            String username
    ) {
        User user = purchaseService.currentUser(username);
        PurchaseService.requireManager(user);
        Purchase purchase = purchaseService.lockAccessiblePurchase(user, purchaseId);
        String idempotencyKey = request.idempotencyKey().strip();
        if (idempotencyKey.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency key is required"
            );
        }

        String requestHash = requestHash(purchaseId, request);
        PurchaseReceipt priorReceipt = receiptRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);
        if (priorReceipt != null) {
            if (!priorReceipt.getPurchase().getId().equals(purchaseId)
                    || !priorReceipt.getRequestHash().equals(requestHash)) {
                throw PurchaseService.conflict(
                        "Idempotency key was already used with a different request",
                        null
                );
            }
            return receiptResponse(priorReceipt);
        }

        if (purchase.getStatus() != PurchaseStatus.ORDERED
                && purchase.getStatus() != PurchaseStatus.PARTIALLY_RECEIVED) {
            throw PurchaseService.conflict(
                    "Only ordered purchases can receive goods",
                    null
            );
        }

        Set<Long> requestItemIds = new HashSet<>();
        for (ReceivePurchaseItemRequest item : request.items()) {
            if (!requestItemIds.add(item.purchaseItemId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A purchase item may appear only once in a receipt"
                );
            }
        }

        List<PurchaseItem> allItems = purchaseItemRepository
                .findAllByPurchaseIdForUpdate(purchaseId);
        Map<Long, PurchaseItem> itemById = new HashMap<>();
        allItems.forEach(item -> itemById.put(item.getId(), item));
        if (requestItemIds.stream().anyMatch(id -> !itemById.containsKey(id))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receipt contains an item that does not belong to this purchase"
            );
        }

        Map<Long, Material> lockedMaterials = new HashMap<>();
        List<PurchaseItem> receivedItems = requestItemIds.stream()
                .map(itemById::get)
                .sorted(Comparator.comparing(item -> item.getMaterialId()))
                .toList();
        for (PurchaseItem item : receivedItems) {
            Material material = materialRepository
                    .findByIdAndBranchIdForUpdate(
                            item.getMaterialId(),
                            purchase.getBranch().getId()
                    )
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Purchase material no longer exists in its branch"
                    ));
            lockedMaterials.put(material.getId(), material);
        }

        PurchaseReceipt receipt = new PurchaseReceipt(
                purchase,
                idempotencyKey,
                requestHash,
                user,
                PurchaseService.normalize(request.notes())
        );
        try {
            receiptRepository.saveAndFlush(receipt);
        } catch (DataIntegrityViolationException exception) {
            throw PurchaseService.conflict(
                    "Idempotency key has already been used",
                    exception
            );
        }

        for (ReceivePurchaseItemRequest requestedItem : request.items()) {
            PurchaseItem item = itemById.get(requestedItem.purchaseItemId());
            try {
                item.receive(requestedItem.quantityReceived());
            } catch (IllegalArgumentException exception) {
                throw PurchaseService.conflict(exception.getMessage(), exception);
            }
            lockedMaterials.get(item.getMaterialId())
                    .increaseStock(requestedItem.quantityReceived(), user);
            receiptItemRepository.save(new PurchaseReceiptItem(
                    receipt,
                    item,
                    requestedItem.quantityReceived()
            ));
        }

        boolean fullyReceived = allItems.stream().allMatch(item ->
                item.getQuantityReceived().compareTo(item.getQuantityOrdered()) == 0
        );
        purchase.recordReceipt(fullyReceived, user);
        receiptItemRepository.flush();
        purchaseRepository.flush();
        purchaseItemRepository.flush();
        materialRepository.flush();
        entityManager.refresh(receipt);
        return receiptResponse(receipt);
    }

    @Transactional(readOnly = true)
    public List<PurchaseReceiptResponse> list(
            Long purchaseId,
            Long branchId,
            String username
    ) {
        User user = purchaseService.currentUser(username);
        Purchase purchase = purchaseService.accessiblePurchase(user, purchaseId, branchId);
        return receiptRepository.findByPurchase_IdOrderByReceivedAtDesc(purchase.getId())
                .stream()
                .map(this::receiptResponse)
                .toList();
    }

    private PurchaseReceiptResponse receiptResponse(PurchaseReceipt receipt) {
        return PurchaseReceiptResponse.from(
                receipt,
                receiptItemRepository.findByReceipt_IdOrderById(receipt.getId())
        );
    }

    private static String requestHash(
            Long purchaseId,
            ReceivePurchaseRequest request
    ) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream output = new DataOutputStream(bytes)) {
                output.writeLong(purchaseId);
                writeNullable(output, PurchaseService.normalize(request.notes()));
                List<ReceivePurchaseItemRequest> sorted = new ArrayList<>(request.items());
                sorted.sort(Comparator.comparing(ReceivePurchaseItemRequest::purchaseItemId));
                output.writeInt(sorted.size());
                for (ReceivePurchaseItemRequest item : sorted) {
                    output.writeLong(item.purchaseItemId());
                    writeNullable(output, item.quantityReceived()
                            .stripTrailingZeros()
                            .toPlainString());
                }
            }
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray());
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Unable to hash receipt request", exception);
        }
    }

    private static void writeNullable(DataOutputStream output, String value)
            throws IOException {
        if (value == null) {
            output.writeInt(-1);
            return;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        output.writeInt(bytes.length);
        output.write(bytes);
    }
}
