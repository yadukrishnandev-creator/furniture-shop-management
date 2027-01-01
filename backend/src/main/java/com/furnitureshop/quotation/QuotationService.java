
package com.furnitureshop.quotation;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.customer.Customer;
import com.furnitureshop.customer.CustomerRepository;
import com.furnitureshop.product.Product;
import com.furnitureshop.product.ProductRepository;
import com.furnitureshop.sales.GstConfiguration;
import com.furnitureshop.sales.GstConfigurationRepository;
import com.furnitureshop.sales.SalesDiscountType;
import com.furnitureshop.sales.SalesOrder;
import com.furnitureshop.sales.SalesOrderItem;
import com.furnitureshop.sales.SalesOrderItemRepository;
import com.furnitureshop.sales.SalesOrderRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class QuotationService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("999999999999.99");

    private final QuotationRepository quotationRepository;
    private final QuotationItemRepository itemRepository;
    private final QuotationSequenceRepository sequenceRepository;
    private final BranchRepository branchRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final GstConfigurationRepository gstConfigurationRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesOrderItemRepository salesOrderItemRepository;

    public QuotationService(
            QuotationRepository quotationRepository,
            QuotationItemRepository itemRepository,
            QuotationSequenceRepository sequenceRepository,
            BranchRepository branchRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            GstConfigurationRepository gstConfigurationRepository,
            SalesOrderRepository salesOrderRepository,
            SalesOrderItemRepository salesOrderItemRepository
    ) {
        this.quotationRepository = quotationRepository;
        this.itemRepository = itemRepository;
        this.sequenceRepository = sequenceRepository;
        this.branchRepository = branchRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.gstConfigurationRepository = gstConfigurationRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.salesOrderItemRepository = salesOrderItemRepository;
    }

    // ---------------------------------------------------------
    // CREATE QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse create(
            CreateQuotationRequest request,
            String username
    ) {
        User user = currentUser(username);

        Branch branch = accessibleBranch(user, request.branchId());

        Customer customer = customerRepository
                .findActiveByIdAndBranchIdForUpdate(
                        request.customerId(),
                        branch.getId()
                )
                .orElseThrow(() -> badRequest(
                        "Active customer not found in the requested branch"
                ));

        int year = LocalDate.now().getYear();

        sequenceRepository.ensureSequenceRow(branch.getId(), year);

        QuotationSequenceId sequenceId =
                new QuotationSequenceId(branch.getId(), year);

        QuotationSequence sequence = sequenceRepository
                .findByIdForUpdate(sequenceId)
                .orElseThrow(() -> new IllegalStateException(
                        "Quotation sequence row was not created"
                ));

        long sequenceNumber;

        try {
            sequenceNumber = sequence.allocateNext();
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        }

        sequenceRepository.saveAndFlush(sequence);

        String quotationNumber = "QUO-"
                + branch.getCode()
                + "-"
                + year
                + "-"
                + String.format(Locale.ROOT, "%06d", sequenceNumber);

        Quotation quotation = quotationRepository.saveAndFlush(
                new Quotation(
                        branch,
                        customer,
                        quotationNumber,
                        request.validUntil(),
                        user,
                        normalizeNotes(request.notes())
                )
        );

        return response(quotation);
    }

    // ---------------------------------------------------------
    // LIST QUOTATIONS
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<QuotationResponse> list(
            Long requestedBranchId,
            QuotationStatus status,
            Long customerId,
            LocalDate createdFrom,
            LocalDate createdTo,
            Pageable pageable,
            String username
    ) {
        User user = currentUser(username);

        Long branchId = authorizedBranchId(user, requestedBranchId);

        if (customerId != null && customerId <= 0) {
            throw badRequest("Customer ID must be greater than zero");
        }

        if (createdFrom != null
                && createdTo != null
                && createdTo.isBefore(createdFrom)) {
            throw badRequest(
                    "Created-to date must not be before created-from date"
            );
        }

        LocalDateTime from = createdFrom == null
                ? null
                : createdFrom.atStartOfDay();

        LocalDateTime until;

        try {
            until = createdTo == null
                    ? null
                    : createdTo.plusDays(1).atStartOfDay();
        } catch (DateTimeException exception) {
            throw badRequest(
                    "Created-to date is outside the supported range"
            );
        }

        Page<Quotation> quotations = quotationRepository.search(
                branchId,
                status,
                customerId,
                from,
                until,
                pageable
        );

        Map<Long, List<QuotationItem>> itemsByQuotation =
                new HashMap<>();

        if (!quotations.isEmpty()) {
            List<Long> ids = quotations.getContent()
                    .stream()
                    .map(Quotation::getId)
                    .toList();

            for (QuotationItem item :
                    itemRepository.findByQuotationIdInOrderByIdAsc(ids)) {

                itemsByQuotation
                        .computeIfAbsent(
                                item.getQuotationId(),
                                ignored -> new ArrayList<>()
                        )
                        .add(item);
            }
        }

        return quotations.map(quotation ->
                QuotationResponse.from(
                        quotation,
                        itemsByQuotation.getOrDefault(
                                quotation.getId(),
                                List.of()
                        )
                )
        );
    }

    // ---------------------------------------------------------
    // GET QUOTATION
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public QuotationResponse get(
            Long quotationId,
            Long requestedBranchId,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation = accessibleQuotation(
                user,
                quotationId,
                requestedBranchId
        );

        return response(quotation);
    }

    // ---------------------------------------------------------
    // UPDATE DRAFT QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse update(
            Long quotationId,
            UpdateQuotationRequest request,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation = lockAccessibleQuotation(user, quotationId);

        requireDraft(quotation);

        checkVersion(
                quotation.getVersion(),
                request.version(),
                "Quotation"
        );

        Totals totals = calculateTotals(
                itemRepository.findByQuotationIdOrderByIdAsc(quotationId)
        );

        quotation.updateDraft(
                normalizeNotes(request.notes()),
                request.validUntil(),
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        );

        quotationRepository.saveAndFlush(quotation);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // ADD QUOTATION ITEM
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse addItem(
            Long quotationId,
            AddQuotationItemRequest request,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        requireDraft(quotation);

        Product product = activeProductForBranch(
                request.productId()
        );

        PricedLine line = priceLine(
                user,
                product,
                request.quantity(),
                request.unitPriceOverride(),
                request.discountType(),
                request.discountValue(),
                request.gstCode()
        );

        QuotationItem item = new QuotationItem(
                quotation,
                product,
                product.getSku(),
                product.getName(),
                product.getCategory().name(),
                product.getDescription(),
                product.getMaterial(),
                product.getDimensions(),
                product.getImageUrl(),
                request.quantity(),
                line.unitPrice(),
                line.discountType(),
                line.discountValue(),
                line.grossAmount(),
                line.discountAmount(),
                line.gstConfiguration(),
                line.gstCode(),
                line.gstRate(),
                line.taxableAmount(),
                line.taxAmount(),
                line.lineTotal()
        );

        itemRepository.saveAndFlush(item);

        recalculate(quotation, user);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // UPDATE QUOTATION ITEM
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse updateItem(
            Long quotationId,
            Long itemId,
            UpdateQuotationItemRequest request,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        requireDraft(quotation);

        QuotationItem item = itemRepository
                .findByIdAndQuotationId(itemId, quotationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Quotation item not found"
                ));

        checkVersion(
                item.getVersion(),
                request.version(),
                "Quotation item"
        );

        System.out.println("Quotation ID: " + quotationId);
        System.out.println("Item ID: " + itemId);
        System.out.println("Request version: " + request.version());
        System.out.println("Product ID: " + request.productId());
        System.out.println("Quantity: " + request.quantity());

        Product product = activeProductForBranch(
                request.productId()
        );

        PricedLine line = priceLine(
                user,
                product,
                request.quantity(),
                request.unitPriceOverride(),
                request.discountType(),
                request.discountValue(),
                item.getGstCodeSnapshot()
        );

        item.updateDraftDetails(
                product,
                product.getSku(),
                product.getName(),
                product.getCategory().name(),
                product.getDescription(),
                product.getMaterial(),
                product.getDimensions(),
                product.getImageUrl(),
                request.quantity(),
                line.unitPrice(),
                line.discountType(),
                line.discountValue(),
                line.grossAmount(),
                line.discountAmount(),
                line.gstConfiguration(),
                line.gstCode(),
                line.gstRate(),
                line.taxableAmount(),
                line.taxAmount(),
                line.lineTotal()
        );

        itemRepository.saveAndFlush(item);

        recalculate(quotation, user);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // REMOVE QUOTATION ITEM
    // ---------------------------------------------------------

    @Transactional
    public void removeItem(
            Long quotationId,
            Long itemId,
            Long version,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        requireDraft(quotation);

        QuotationItem item = itemRepository
                .findByIdAndQuotationId(itemId, quotationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Quotation item not found"
                ));

        checkVersion(
                item.getVersion(),
                version,
                "Quotation item"
        );

        itemRepository.delete(item);
        itemRepository.flush();

        recalculate(quotation, user);
    }

    // ---------------------------------------------------------
    // SEND QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse send(
            Long quotationId,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        requireDraft(quotation);

        List<QuotationItem> items =
                itemRepository.findByQuotationIdOrderByIdAsc(quotationId);

        if (items.isEmpty()) {
            throw badRequest(
                    "A quotation must contain at least one item before sending"
            );
        }

        quotation.changeStatus(QuotationStatus.SENT, user);

        quotationRepository.saveAndFlush(quotation);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // ACCEPT QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse accept(
            Long quotationId,
            String username
    ) {
        return changeSentStatus(
                quotationId,
                QuotationStatus.ACCEPTED,
                username
        );
    }

    // ---------------------------------------------------------
    // REJECT QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse reject(
            Long quotationId,
            String username
    ) {
        return changeSentStatus(
                quotationId,
                QuotationStatus.REJECTED,
                username
        );
    }

    // ---------------------------------------------------------
    // CANCEL QUOTATION
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse cancel(
            Long quotationId,
            String username
    ) {
        return changeSentStatus(
                quotationId,
                QuotationStatus.CANCELLED,
                username
        );
    }

    private QuotationResponse changeSentStatus(
            Long quotationId,
            QuotationStatus newStatus,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        if (quotation.getStatus() != QuotationStatus.SENT) {
            throw conflict(
                    "Only sent quotations can change to " + newStatus
            );
        }

        quotation.changeStatus(newStatus, user);

        quotationRepository.saveAndFlush(quotation);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // CONVERT ACCEPTED QUOTATION TO SALES ORDER
    // ---------------------------------------------------------

    @Transactional
    public QuotationResponse convertToSalesOrder(
            Long quotationId,
            String username
    ) {
        User user = currentUser(username);

        Quotation quotation =
                lockAccessibleQuotation(user, quotationId);

        if (quotation.getStatus() != QuotationStatus.ACCEPTED) {
            throw conflict(
                    "Only accepted quotations can be converted into sales orders"
            );
        }

        if (quotation.getConvertedSalesOrder() != null) {
            throw conflict(
                    "Quotation has already been converted into a sales order"
            );
        }

        Branch branch = accessibleBranch(
                user,
                quotation.getBranchId()
        );

        Customer customer = customerRepository
                .findActiveByIdAndBranchIdForUpdate(
                        quotation.getCustomerId(),
                        branch.getId()
                )
                .orElseThrow(() -> badRequest(
                        "Active customer not found in quotation branch"
                ));

        List<QuotationItem> quotationItems =
                itemRepository.findByQuotationIdOrderByIdAsc(quotationId);

        if (quotationItems.isEmpty()) {
            throw conflict(
                    "Quotation must contain items before conversion"
            );
        }

        SalesOrder salesOrder = salesOrderRepository.saveAndFlush(
                new SalesOrder(
                        branch,
                        customer,
                        user,
                        quotation.getNotes()
                )
        );

        List<SalesOrderItem> salesOrderItems =
                quotationItems.stream()
                        .map(item -> new SalesOrderItem(
                                salesOrder,
                                item.getProduct(),
                                item.getProductSkuSnapshot(),
                                item.getProductNameSnapshot(),
                                item.getProductCategorySnapshot(),
                                item.getProductDescriptionSnapshot(),
                                item.getProductMaterialSnapshot(),
                                item.getProductDimensionsSnapshot(),
                                item.getProductImageUrlSnapshot(),
                                item.getQuantity(),
                                0,
                                item.getUnitPrice(),
                                false,
                                item.getDiscountType(),
                                item.getDiscountValue(),
                                item.getGrossAmount(),
                                item.getDiscountAmount(),
                                item.getGstConfiguration(),
                                item.getGstCodeSnapshot(),
                                item.getGstRate(),
                                item.getTaxableAmount(),
                                item.getTaxAmount(),
                                item.getLineTotal()
                        ))
                        .toList();

        salesOrderItemRepository.saveAllAndFlush(salesOrderItems);

        salesOrder.updateDraft(
                quotation.getNotes(),
                quotation.getSubtotal(),
                quotation.getDiscountTotal(),
                quotation.getTaxTotal(),
                quotation.getGrandTotal(),
                user
        );

        salesOrderRepository.saveAndFlush(salesOrder);

        quotation.markConverted(salesOrder, user);

        quotationRepository.saveAndFlush(quotation);

        return response(quotation);
    }

    // ---------------------------------------------------------
    // PRICING
    // ---------------------------------------------------------

    private PricedLine priceLine(
            User user,
            Product product,
            long quantity,
            BigDecimal overridePrice,
            SalesDiscountType discountType,
            BigDecimal requestedDiscount,
            String requestedGstCode
    ) {
        if (overridePrice != null && user.getRole() != Role.ADMIN) {
            throw forbidden(
                    "Only ADMIN may override product selling prices"
            );
        }

        if (quantity <= 0) {
            throw badRequest("Quantity must be greater than zero");
        }

        if (discountType == null || requestedDiscount == null) {
            throw badRequest(
                    "Discount type and value are required"
            );
        }

        BigDecimal unitPrice = money(
                overridePrice == null
                        ? product.getSellingPrice()
                        : overridePrice
        );

        BigDecimal grossAmount = money(
                unitPrice.multiply(BigDecimal.valueOf(quantity))
        );

        BigDecimal discountValue = money(requestedDiscount);

        BigDecimal discountAmount;

        switch (discountType) {
            case NONE -> {
                if (discountValue.signum() != 0) {
                    throw badRequest(
                            "NONE discount type requires a zero discount value"
                    );
                }

                discountAmount = BigDecimal.ZERO.setScale(2);
            }

            case FIXED -> {
                if (discountValue.compareTo(grossAmount) > 0) {
                    throw badRequest(
                            "Fixed discount cannot exceed the line gross amount"
                    );
                }

                discountAmount = discountValue;
            }

            case PERCENTAGE -> {
                if (discountValue.compareTo(ONE_HUNDRED) > 0) {
                    throw badRequest(
                            "Percentage discount cannot exceed 100"
                    );
                }

                discountAmount = money(
                        grossAmount.multiply(discountValue)
                                .divide(
                                        ONE_HUNDRED,
                                        2,
                                        RoundingMode.HALF_UP
                                )
                );
            }

            default -> throw badRequest("Unsupported discount type");
        }

        BigDecimal taxableAmount = money(
                grossAmount.subtract(discountAmount)
        );

        if (requestedGstCode == null || requestedGstCode.isBlank()) {
            throw badRequest("GST code is required");
        }

        String gstCode = requestedGstCode.strip();

        List<GstConfiguration> configurations =
                gstConfigurationRepository.findActiveForDate(
                        gstCode,
                        LocalDate.now()
                );

        if (configurations.isEmpty()) {
            throw badRequest(
                    "No active GST configuration applies to the supplied GST code"
            );
        }

        if (configurations.size() != 1) {
            throw conflict(
                    "GST code has multiple active configurations for today"
            );
        }

        GstConfiguration gst = configurations.get(0);

        BigDecimal gstRate = gst.getRate();

        BigDecimal taxAmount = money(
                taxableAmount.multiply(gstRate)
                        .divide(
                                ONE_HUNDRED,
                                2,
                                RoundingMode.HALF_UP
                        )
        );

        BigDecimal lineTotal = money(
                taxableAmount.add(taxAmount)
        );

        return new PricedLine(
                unitPrice,
                discountType,
                discountValue,
                grossAmount,
                discountAmount,
                gst,
                gstCode,
                gstRate,
                taxableAmount,
                taxAmount,
                lineTotal
        );
    }

    // ---------------------------------------------------------
    // PRODUCT VALIDATION
    // ---------------------------------------------------------

    private Product activeProductForBranch(Long productId) {
        return productRepository
                .findByIdForUpdate(productId)
                .filter(Product::isActive)
                .orElseThrow(() -> badRequest(
                        "Active product not found"
                ));
    }

    // ---------------------------------------------------------
    // TOTAL CALCULATION
    // ---------------------------------------------------------

    private void recalculate(
            Quotation quotation,
            User user
    ) {
        Totals totals = calculateTotals(
                itemRepository.findByQuotationIdOrderByIdAsc(
                        quotation.getId()
                )
        );

        quotation.updateDraft(
                quotation.getNotes(),
                quotation.getValidUntil(),
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        );

        quotationRepository.saveAndFlush(quotation);
    }

    private static Totals calculateTotals(
            List<QuotationItem> items
    ) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO;
        BigDecimal taxes = BigDecimal.ZERO;

        for (QuotationItem item : items) {
            subtotal = subtotal.add(item.getGrossAmount());
            discounts = discounts.add(item.getDiscountAmount());
            taxes = taxes.add(item.getTaxAmount());
        }

        subtotal = money(subtotal);
        discounts = money(discounts);
        taxes = money(taxes);

        BigDecimal grandTotal = money(
                subtotal.subtract(discounts).add(taxes)
        );

        return new Totals(
                subtotal,
                discounts,
                taxes,
                grandTotal
        );
    }

    // ---------------------------------------------------------
    // RESPONSE
    // ---------------------------------------------------------

    private QuotationResponse response(Quotation quotation) {
        return QuotationResponse.from(
                quotation,
                itemRepository.findByQuotationIdOrderByIdAsc(
                        quotation.getId()
                )
        );
    }

    // ---------------------------------------------------------
    // ACCESS CONTROL
    // ---------------------------------------------------------

    private Quotation lockAccessibleQuotation(
            User user,
            Long quotationId
    ) {
        if (quotationId == null || quotationId <= 0) {
            throw badRequest("Quotation ID must be greater than zero");
        }

        if (user.getRole() == Role.ADMIN) {
            return quotationRepository.findByIdForUpdate(quotationId)
                    .orElseThrow(() -> notFound(quotationId));
        }

        Long branchId = assignedBranchId(user);

        accessibleBranch(user, branchId);

        return quotationRepository
                .findByIdAndBranchIdForUpdate(
                        quotationId,
                        branchId
                )
                .orElseThrow(() -> notFound(quotationId));
    }

    private Quotation accessibleQuotation(
            User user,
            Long quotationId,
            Long requestedBranchId
    ) {
        if (quotationId == null || quotationId <= 0) {
            throw badRequest("Quotation ID must be greater than zero");
        }

        if (user.getRole() == Role.ADMIN) {
            if (requestedBranchId != null) {
                accessibleBranch(user, requestedBranchId);

                return quotationRepository
                        .findByIdAndBranchId(
                                quotationId,
                                requestedBranchId
                        )
                        .orElseThrow(() -> notFound(quotationId));
            }

            return quotationRepository.findById(quotationId)
                    .orElseThrow(() -> notFound(quotationId));
        }

        Long branchId = assignedBranchId(user);

        if (requestedBranchId != null
                && !branchId.equals(requestedBranchId)) {
            throw forbidden("Access denied for this branch");
        }

        accessibleBranch(user, branchId);

        return quotationRepository
                .findByIdAndBranchId(quotationId, branchId)
                .orElseThrow(() -> notFound(quotationId));
    }

    private Long authorizedBranchId(
            User user,
            Long requestedBranchId
    ) {
        if (user.getRole() == Role.ADMIN) {
            if (requestedBranchId != null) {
                accessibleBranch(user, requestedBranchId);
            }

            return requestedBranchId;
        }

        Long branchId = assignedBranchId(user);

        if (requestedBranchId != null
                && !branchId.equals(requestedBranchId)) {
            throw forbidden("Access denied for this branch");
        }

        accessibleBranch(user, branchId);

        return branchId;
    }

    private Branch accessibleBranch(
            User user,
            Long branchId
    ) {
        if (branchId == null || branchId <= 0) {
            throw badRequest("Branch ID must be greater than zero");
        }

        if (user.getRole() != Role.ADMIN
                && !Objects.equals(
                assignedBranchId(user),
                branchId
        )) {
            throw forbidden("Access denied for this branch");
        }

        return branchRepository.findById(branchId)
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Branch not found or inactive"
                ));
    }

    private Long assignedBranchId(User user) {
        if (user.getBranch() == null
                || user.getBranch().getId() == null) {
            throw forbidden("User is not assigned to a branch");
        }

        return user.getBranch().getId();
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> forbidden(
                        "User not found or inactive"
                ));
    }

    // ---------------------------------------------------------
    // VALIDATION HELPERS
    // ---------------------------------------------------------

    private static void requireDraft(Quotation quotation) {
        if (quotation.getStatus() != QuotationStatus.DRAFT) {
            throw conflict("Only draft quotations can be edited");
        }
    }

    private static void checkVersion(
            Long current,
            Long requested,
            String resource
    ) {
        if (!Objects.equals(current, requested)) {
            throw conflict(
                    resource + " has been updated by another user"
            );
        }
    }

    private static BigDecimal money(BigDecimal amount) {
        if (amount == null) {
            throw badRequest("Amount is required");
        }

        BigDecimal scaled = amount.setScale(
                2,
                RoundingMode.HALF_UP
        );

        if (scaled.signum() < 0
                || scaled.compareTo(MAX_AMOUNT) > 0) {
            throw badRequest(
                    "Calculated amount is outside the supported currency range"
            );
        }

        return scaled;
    }

    private static String normalizeNotes(String notes) {
        return notes == null || notes.isBlank()
                ? null
                : notes.strip();
    }

    private static ResponseStatusException badRequest(
            String message
    ) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    private static ResponseStatusException forbidden(
            String message
    ) {
        return new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                message
        );
    }

    private static ResponseStatusException conflict(
            String message
    ) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Quotation not found: " + id
        );
    }

    // ---------------------------------------------------------
    // INTERNAL RECORDS
    // ---------------------------------------------------------

    private record PricedLine(
            BigDecimal unitPrice,
            SalesDiscountType discountType,
            BigDecimal discountValue,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            GstConfiguration gstConfiguration,
            String gstCode,
            BigDecimal gstRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {
    }

    private record Totals(
            BigDecimal subtotal,
            BigDecimal discountTotal,
            BigDecimal taxTotal,
            BigDecimal grandTotal
    ) {
    }
}
