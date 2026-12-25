package com.furnitureshop.purchase;

import com.furnitureshop.inventory.InventoryReferenceType;
import com.furnitureshop.inventory.InventoryService;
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
    private final InventoryService inventoryService;
    private final EntityManager entityManager;

    public PurchaseReceiptService(
            PurchaseService purchaseService,
            PurchaseRepository purchaseRepository,
            PurchaseItemRepository purchaseItemRepository,
            PurchaseReceiptRepository receiptRepository,
            PurchaseReceiptItemRepository receiptItemRepository,
            InventoryService inventoryService,
            EntityManager entityManager
    ) {
        this.purchaseService = purchaseService;
        this.purchaseRepository = purchaseRepository;
        this.purchaseItemRepository = purchaseItemRepository;
        this.receiptRepository = receiptRepository;
        this.receiptItemRepository = receiptItemRepository;
        this.inventoryService = inventoryService;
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
                .findByIdempotencyKeyForUpdate(idempotencyKey)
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

        List<ReceivePurchaseItemRequest> orderedItems = request.items().stream()
                .sorted(Comparator.comparing(requestedItem ->
                        itemById.get(requestedItem.purchaseItemId()).getMaterialId()))
                .toList();
        for (ReceivePurchaseItemRequest requestedItem : orderedItems) {
            PurchaseItem item = itemById.get(requestedItem.purchaseItemId());
            try {
                item.receive(requestedItem.quantityReceived());
            } catch (IllegalArgumentException exception) {
                throw PurchaseService.conflict(exception.getMessage(), exception);
            }
            inventoryService.stockIn(
                    purchase.getBranch().getId(),
                    item.getMaterialId(),
                    requestedItem.quantityReceived(),
                    InventoryReferenceType.PURCHASE_RECEIPT,
                    receipt.getId(),
                    username
            );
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
