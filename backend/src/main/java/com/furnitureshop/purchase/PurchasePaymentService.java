package com.furnitureshop.purchase;

import com.furnitureshop.user.User;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PurchasePaymentService {

    private final PurchaseService purchaseService;
    private final PurchaseRepository purchaseRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final PurchasePaymentRepository paymentRepository;
    private final EntityManager entityManager;

    public PurchasePaymentService(
            PurchaseService purchaseService,
            PurchaseRepository purchaseRepository,
            PurchaseItemRepository purchaseItemRepository,
            PurchasePaymentRepository paymentRepository,
            EntityManager entityManager
    ) {
        this.purchaseService = purchaseService;
        this.purchaseRepository = purchaseRepository;
        this.purchaseItemRepository = purchaseItemRepository;
        this.paymentRepository = paymentRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public PurchasePaymentResponse create(
            Long purchaseId,
            CreatePurchasePaymentRequest request,
            String username
    ) {
        User user = purchaseService.currentUser(username);
        PurchaseService.requireManager(user);
        Purchase purchase = purchaseService.lockAccessiblePurchase(user, purchaseId);
        if (purchase.getStatus() == PurchaseStatus.DRAFT
                || purchase.getStatus() == PurchaseStatus.CANCELLED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payments are not accepted for draft or cancelled purchases"
            );
        }

        List<PurchaseItem> items = purchaseItemRepository
                .findAllByPurchaseIdForUpdate(purchaseId);
        BigDecimal total = items.stream()
                .map(item -> item.getQuantityOrdered().multiply(item.getUnitCost()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = paymentRepository.sumAmountsByPurchaseId(purchaseId);
        BigDecimal outstanding = total.subtract(paid);

        if (request.amount().compareTo(outstanding) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment amount exceeds the outstanding purchase amount"
            );
        }

        PurchasePayment payment = new PurchasePayment(
                purchase,
                request.amount(),
                request.paymentMethod(),
                request.paymentDate(),
                PurchaseService.normalize(request.referenceNumber()),
                PurchaseService.normalize(request.notes()),
                user
        );
        PurchasePayment saved = paymentRepository.saveAndFlush(payment);
        entityManager.refresh(saved);
        return PurchasePaymentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PurchasePaymentResponse> list(
            Long purchaseId,
            Long branchId,
            String username
    ) {
        User user = purchaseService.currentUser(username);
        Purchase purchase = purchaseService.accessiblePurchase(user, purchaseId, branchId);
        return paymentRepository.findByPurchase_IdOrderByPaymentDateDesc(purchase.getId())
                .stream()
                .map(PurchasePaymentResponse::from)
                .toList();
    }
}
