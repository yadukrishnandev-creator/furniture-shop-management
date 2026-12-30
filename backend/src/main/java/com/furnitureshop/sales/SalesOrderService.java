package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.customer.Customer;
import com.furnitureshop.customer.CustomerRepository;
import com.furnitureshop.inventory.InventoryService;
import com.furnitureshop.inventory.ProductInventoryReferenceType;
import com.furnitureshop.product.Product;
import com.furnitureshop.product.ProductBranchInventory;
import com.furnitureshop.product.ProductBranchInventoryId;
import com.furnitureshop.product.ProductBranchInventoryRepository;
import com.furnitureshop.product.ProductRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.time.Month;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

@Service
public class SalesOrderService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");

    private final SalesOrderRepository orderRepository;
    private final SalesOrderItemRepository itemRepository;
    private final BranchRepository branchRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductBranchInventoryRepository productBranchInventoryRepository;
    private final GstConfigurationRepository gstConfigurationRepository;
    private final SalesInvoiceRepository invoiceRepository;
    private final SalesInvoiceItemRepository invoiceItemRepository;
    private final SalesInvoiceSequenceRepository invoiceSequenceRepository;
    private final EntityManager entityManager;
    private final InventoryService inventoryService;
    private final SalesFulfilmentRepository fulfilmentRepository;
    private final SalesFulfilmentItemRepository fulfilmentItemRepository;

    public SalesOrderService(
            SalesOrderRepository orderRepository,
            SalesOrderItemRepository itemRepository,
            BranchRepository branchRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            ProductBranchInventoryRepository productBranchInventoryRepository,
            GstConfigurationRepository gstConfigurationRepository,
            SalesInvoiceRepository invoiceRepository,
            SalesInvoiceItemRepository invoiceItemRepository,
            SalesInvoiceSequenceRepository invoiceSequenceRepository,
            EntityManager entityManager,
            InventoryService inventoryService,
            SalesFulfilmentRepository fulfilmentRepository,
            SalesFulfilmentItemRepository fulfilmentItemRepository
    ) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.branchRepository = branchRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.productBranchInventoryRepository = productBranchInventoryRepository;
        this.gstConfigurationRepository = gstConfigurationRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.invoiceSequenceRepository = invoiceSequenceRepository;
        this.entityManager = entityManager;
        this.inventoryService = inventoryService;
        this.fulfilmentRepository = fulfilmentRepository;
        this.fulfilmentItemRepository = fulfilmentItemRepository;
    }

    @Transactional
    public SalesOrderResponse create(CreateSalesOrderRequest request, String username) {
        User user = currentUser(username);
        Branch branch = accessibleBranch(user, request.branchId());
        Customer customer = customerRepository
                .findByIdAndBranch_IdAndActiveTrue(request.customerId(), branch.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Active customer not found in the requested branch"
                ));

        SalesOrder order = orderRepository.saveAndFlush(new SalesOrder(
                branch,
                customer,
                user,
                normalizeNotes(request.notes())
        ));
        return SalesOrderResponse.from(order, List.of());
    }

    @Transactional(readOnly = true)
    public Page<SalesOrderResponse> list(
            Long requestedBranchId,
            SalesOrderStatus status,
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
        if (createdFrom != null && createdTo != null && createdTo.isBefore(createdFrom)) {
            throw badRequest("Created-to date must not be before created-from date");
        }
        LocalDateTime from = createdFrom == null ? null : createdFrom.atStartOfDay();
        LocalDateTime until;
        try {
            until = createdTo == null ? null : createdTo.plusDays(1).atStartOfDay();
        } catch (DateTimeException exception) {
            throw badRequest("Created-to date is outside the supported range");
        }
        Page<SalesOrder> orders = orderRepository.search(
                branchId,
                status,
                customerId,
                from,
                until,
                pageable
        );
        Map<Long, List<SalesOrderItem>> itemsByOrder = new HashMap<>();
        if (!orders.isEmpty()) {
            List<Long> orderIds = orders.getContent().stream().map(SalesOrder::getId).toList();
            for (SalesOrderItem item : itemRepository.findBySalesOrderIdInOrderByIdAsc(orderIds)) {
                itemsByOrder.computeIfAbsent(item.getSalesOrderId(), ignored -> new ArrayList<>())
                        .add(item);
            }
        }
        return orders.map(order -> SalesOrderResponse.from(
                order,
                itemsByOrder.getOrDefault(order.getId(), List.of())
        ));
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse get(Long orderId, Long requestedBranchId, String username) {
        User user = currentUser(username);
        SalesOrder order = accessibleOrder(user, orderId, requestedBranchId);
        return response(order);
    }

    @Transactional
    public SalesInvoiceResponse confirm(Long orderId, String username) {
        User user = currentUser(username);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        requireDraft(order);
        Branch branch = accessibleBranch(user, order.getBranchId());
        Customer customer = customerRepository
                .findActiveByIdAndBranchIdForUpdate(order.getCustomerId(), branch.getId())
                .orElseThrow(() -> badRequest(
                        "Active customer not found in the order branch"
                ));
        List<SalesOrderItem> items = itemRepository.findBySalesOrderIdOrderByIdAsc(orderId);
        if (items.isEmpty()) {
            throw badRequest("A sales order must contain at least one item before confirmation");
        }


        items.stream()
                .map(item -> item.getProduct().getId())
                .distinct()
                .sorted()
                .forEach(productId ->
                        validateActiveProductForConfirmation(
                                productId,
                                branch.getId()
                        )
                );


        for (SalesOrderItem item : items) {
            validateConfirmableItem(item);
        }
        Totals totals = calculateTotals(items);
        String fiscalPeriod = fiscalPeriod(LocalDate.now());
        invoiceSequenceRepository.ensureSequenceRow(branch.getId(), fiscalPeriod);
        SalesInvoiceSequenceId sequenceId =
                new SalesInvoiceSequenceId(branch.getId(), fiscalPeriod);
        SalesInvoiceSequence sequence = invoiceSequenceRepository.findByIdForUpdate(sequenceId)
                .orElseThrow(() -> new IllegalStateException(
                        "Invoice sequence row was not created"
                ));
        long sequenceNumber;
        try {
            sequenceNumber = sequence.allocateNext();
        } catch (IllegalStateException exception) {
            throw conflict(exception.getMessage());
        }
        invoiceSequenceRepository.saveAndFlush(sequence);
        String invoiceNumber = invoiceNumber(branch.getCode(), fiscalPeriod, sequenceNumber);

        SalesInvoice invoice = invoiceRepository.saveAndFlush(new SalesInvoice(
                order,
                invoiceNumber,
                fiscalPeriod,
                sequenceNumber,
                branch.getCode(),
                branch.getName(),
                branch.getAddress(),
                customer.getName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getAddress(),
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        ));
        List<SalesInvoiceItem> invoiceItems = items.stream()
                .map(item -> new SalesInvoiceItem(
                        invoice,
                        item,
                        item.getProductSkuSnapshot(),
                        item.getProductNameSnapshot(),
                        item.getProductCategorySnapshot(),
                        item.getProductDescriptionSnapshot(),
                        item.getProductMaterialSnapshot(),
                        item.getProductDimensionsSnapshot(),
                        item.getProductImageUrlSnapshot(),
                        item.getQuantityOrdered(),
                        item.getUnitPrice(),
                        item.getDiscountType(),
                        item.getDiscountValue(),
                        item.getGrossAmount(),
                        item.getDiscountAmount(),
                        item.getGstCodeSnapshot(),
                        item.getGstRate(),
                        item.getTaxableAmount(),
                        item.getTaxAmount(),
                        item.getLineTotal()
                ))
                .toList();
        invoiceItemRepository.saveAllAndFlush(invoiceItems);
        order.confirm(
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        );
        orderRepository.saveAndFlush(order);

        // SalesInvoice is immutable. Detach it before reloading so Hibernate
        // can retrieve database-generated fields such as issuedAt without
        // attempting an unsupported WRITE lock during refresh.
        entityManager.detach(invoice);

        SalesInvoice savedInvoice = invoiceRepository.findById(invoice.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Created invoice could not be retrieved"
                ));

        return invoiceResponse(savedInvoice);
    }

    @Transactional(readOnly = true)
    public SalesInvoiceResponse getInvoice(
            Long invoiceId,
            Long requestedBranchId,
            String username
    ) {
        User user = currentUser(username);
        if (invoiceId == null || invoiceId <= 0) {
            throw badRequest("Invoice ID must be greater than zero");
        }
        SalesInvoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sales invoice not found"
                ));
        accessibleOrder(user, invoice.getSalesOrderId(), requestedBranchId);
        return invoiceResponse(invoice);
    }

    @Transactional(readOnly = true)
    public SalesInvoiceResponse getInvoiceForOrder(
            Long orderId,
            Long requestedBranchId,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = accessibleOrder(user, orderId, requestedBranchId);
        SalesInvoice invoice = invoiceRepository.findBySalesOrderId(order.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Invoice has not been issued for this sales order"
                ));
        return invoiceResponse(invoice);
    }

    private SalesInvoiceResponse invoiceResponse(SalesInvoice invoice) {
        return SalesInvoiceResponse.from(
                invoice,
                invoiceItemRepository.findByInvoiceIdOrderByIdAsc(invoice.getId())
        );
    }

    @Transactional
    public SalesFulfilmentResponse fulfil(
            Long orderId,
            CreateSalesFulfilmentRequest request,
            String idempotencyKey,
            String username
    ) {
        User user = currentUser(username);
        requireFulfilmentManager(user);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        Branch branch = accessibleBranch(user, order.getBranchId());
        String key = normalizeIdempotencyKey(idempotencyKey);
        String notes = normalizeNotes(request == null ? null : request.notes());
        List<SalesFulfilmentLineRequest> requestedItems =
                normalizeFulfilmentItems(request);
        String requestHash = fulfilmentRequestHash(notes, requestedItems);

        SalesFulfilment existing = fulfilmentRepository
                .findBySalesOrderIdAndIdempotencyKey(orderId, key)
                .orElse(null);
        if (existing != null) {
            if (!existing.getRequestHash().equals(requestHash)) {
                throw conflict("Idempotency key was already used with a different request");
            }
            return fulfilmentResponse(existing);
        }
        if (order.getStatus() != SalesOrderStatus.CONFIRMED
                && order.getStatus() != SalesOrderStatus.PARTIALLY_FULFILLED) {
            throw conflict("Only confirmed or partially fulfilled orders can be fulfilled");
        }

        List<SalesOrderItem> orderItems = itemRepository
                .findBySalesOrderIdOrderByIdAsc(orderId);
        Map<Long, SalesOrderItem> orderItemsById = new HashMap<>();
        for (SalesOrderItem item : orderItems) {
            orderItemsById.put(item.getId(), item);
        }
        Map<Long, Long> productQuantities = new TreeMap<>();
        for (SalesFulfilmentLineRequest line : requestedItems) {
            SalesOrderItem orderItem = orderItemsById.get(line.salesOrderItemId());
            if (orderItem == null) {
                throw badRequest("Fulfilment item does not belong to this sales order");
            }
            long remaining = orderItem.getQuantityOrdered() - orderItem.getQuantityFulfilled();
            if (line.quantity() > remaining) {
                throw conflict("Fulfilment quantity exceeds the remaining order quantity");
            }
            try {
                productQuantities.merge(
                        orderItem.getProduct().getId(),
                        line.quantity(),
                        Math::addExact
                );
            } catch (ArithmeticException exception) {
                throw badRequest("Fulfilment quantity exceeds the supported range");
            }
        }

        for (Map.Entry<Long, Long> productQuantity : productQuantities.entrySet()) {
            ProductBranchInventory inventory = productBranchInventoryRepository
                    .findByBranchIdAndProductIdForUpdate(
                            branch.getId(),
                            productQuantity.getKey()
                    )
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Product is not assigned to the order branch"
                    ));
            if (inventory.getQuantity() < productQuantity.getValue()) {
                throw conflict("Insufficient product stock");
            }
        }

        SalesFulfilment fulfilment = fulfilmentRepository.saveAndFlush(
                new SalesFulfilment(order, key, requestHash, notes, user)
        );
        for (SalesFulfilmentLineRequest line : requestedItems) {
            SalesOrderItem orderItem = orderItemsById.get(line.salesOrderItemId());
            SalesFulfilmentItem fulfilmentItem = fulfilmentItemRepository.saveAndFlush(
                    new SalesFulfilmentItem(fulfilment, orderItem, line.quantity())
            );
            inventoryService.productStockOut(
                    branch.getId(),
                    orderItem.getProduct().getId(),
                    line.quantity(),
                    ProductInventoryReferenceType.SALE,
                    fulfilmentItem.getId(),
                    username
            );
            orderItem.recordFulfilment(line.quantity());
        }
        itemRepository.flush();
        boolean fullyFulfilled = orderItems.stream()
                .allMatch(item -> item.getQuantityFulfilled() == item.getQuantityOrdered());
        order.recordFulfilment(fullyFulfilled, user);
        orderRepository.saveAndFlush(order);
        return fulfilmentResponse(fulfilment);
    }

    @Transactional(readOnly = true)
    public SalesFulfilmentResponse getFulfilment(
            Long orderId,
            Long fulfilmentId,
            Long requestedBranchId,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = accessibleOrder(user, orderId, requestedBranchId);
        SalesFulfilment fulfilment = fulfilmentRepository
                .findByIdAndSalesOrderId(fulfilmentId, order.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sales fulfilment not found"
                ));
        return fulfilmentResponse(fulfilment);
    }

    @Transactional(readOnly = true)
    public List<SalesFulfilmentResponse> fulfilmentHistory(
            Long orderId,
            Long requestedBranchId,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = accessibleOrder(user, orderId, requestedBranchId);
        return fulfilmentRepository.findBySalesOrderIdOrderByFulfilledAtAscIdAsc(order.getId())
                .stream()
                .map(this::fulfilmentResponse)
                .toList();
    }

    private SalesFulfilmentResponse fulfilmentResponse(SalesFulfilment fulfilment) {
        return SalesFulfilmentResponse.from(
                fulfilment,
                fulfilmentItemRepository.findByFulfilmentIdOrderByIdAsc(fulfilment.getId())
        );
    }

    private static List<SalesFulfilmentLineRequest> normalizeFulfilmentItems(
            CreateSalesFulfilmentRequest request
    ) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw badRequest("At least one fulfilment item is required");
        }
        List<SalesFulfilmentLineRequest> items = request.items().stream()
                .sorted((left, right) -> left.salesOrderItemId()
                        .compareTo(right.salesOrderItemId()))
                .toList();
        Long previousId = null;
        for (SalesFulfilmentLineRequest item : items) {
            if (item.salesOrderItemId() == null || item.salesOrderItemId() <= 0
                    || item.quantity() == null || item.quantity() <= 0) {
                throw badRequest("Fulfilment item IDs and quantities must be positive");
            }
            if (item.salesOrderItemId().equals(previousId)) {
                throw badRequest("A sales order item may appear only once per fulfilment");
            }
            previousId = item.salesOrderItemId();
        }
        return items;
    }

    private static String normalizeIdempotencyKey(String key) {
        String normalized = key == null ? null : key.strip();
        if (normalized == null || normalized.isEmpty() || normalized.length() > 100) {
            throw badRequest("Idempotency-Key must contain 1 to 100 characters");
        }
        return normalized;
    }

    private static String fulfilmentRequestHash(
            String notes,
            List<SalesFulfilmentLineRequest> items
    ) {
        StringBuilder canonical = new StringBuilder();
        appendCanonical(canonical, notes == null ? "" : notes);
        for (SalesFulfilmentLineRequest item : items) {
            appendCanonical(canonical, item.salesOrderItemId().toString());
            appendCanonical(canonical, item.quantity().toString());
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static void appendCanonical(StringBuilder target, String value) {
        target.append(value.length()).append(':').append(value).append(';');
    }

    private static void requireFulfilmentManager(User user) {
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.BRANCH_MANAGER) {
            throw forbidden("Only ADMIN and BRANCH_MANAGER can fulfil sales orders");
        }
    }

    private void validateConfirmableItem(SalesOrderItem item) {
        if (item.getQuantityOrdered() <= 0 || item.getQuantityFulfilled() != 0) {
            throw conflict("Draft order item has an invalid ordered or fulfilled quantity");
        }
        BigDecimal unitPrice = requiredSnapshot(item.getUnitPrice(), "Unit price");
        BigDecimal discountValue = requiredSnapshot(item.getDiscountValue(), "Discount value");
        BigDecimal grossAmount = money(unitPrice.multiply(
                BigDecimal.valueOf(item.getQuantityOrdered())
        ));
        if (grossAmount.compareTo(item.getGrossAmount()) != 0) {
            throw conflict("Order item gross amount does not match its price and quantity");
        }
        BigDecimal discountAmount = switch (item.getDiscountType()) {
            case NONE -> {
                if (discountValue.signum() != 0) {
                    throw conflict("NONE discount type requires a zero discount value");
                }
                yield BigDecimal.ZERO.setScale(2);
            }
            case FIXED -> {
                if (discountValue.compareTo(grossAmount) > 0) {
                    throw conflict("Order item discount exceeds its gross amount");
                }
                yield discountValue;
            }
            case PERCENTAGE -> {
                if (discountValue.signum() < 0 || discountValue.compareTo(ONE_HUNDRED) > 0) {
                    throw conflict("Order item percentage discount is outside the valid range");
                }
                yield money(grossAmount.multiply(discountValue)
                        .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP));
            }
        };
        if (discountAmount.compareTo(item.getDiscountAmount()) != 0) {
            throw conflict("Order item discount amount does not match its discount rule");
        }
        BigDecimal taxableAmount = money(grossAmount.subtract(discountAmount));
        BigDecimal gstRate = requiredSnapshot(item.getGstRate(), "GST rate");
        if (gstRate.signum() < 0 || gstRate.compareTo(ONE_HUNDRED) > 0) {
            throw conflict("Order item GST rate is outside the valid range");
        }
        validateGstSnapshot(item);
        BigDecimal taxAmount = money(taxableAmount.multiply(gstRate)
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP));
        BigDecimal lineTotal = money(taxableAmount.add(taxAmount));
        if (taxableAmount.compareTo(item.getTaxableAmount()) != 0
                || taxAmount.compareTo(item.getTaxAmount()) != 0
                || lineTotal.compareTo(item.getLineTotal()) != 0) {
            throw conflict("Order item financial snapshots are inconsistent");
        }
    }

    private void validateGstSnapshot(SalesOrderItem item) {
        String gstCode = item.getGstCodeSnapshot();
        GstConfiguration storedConfiguration = item.getGstConfiguration();
        if (gstCode == null || gstCode.isBlank() || storedConfiguration == null) {
            throw conflict("Order item is missing its GST configuration snapshot");
        }
        List<GstConfiguration> configurations =
                gstConfigurationRepository.findActiveForDate(gstCode, LocalDate.now());
        boolean hasMatchingConfiguration = configurations.stream().anyMatch(configuration ->
                configuration.getId().equals(storedConfiguration.getId())
                        && configuration.getRate().compareTo(item.getGstRate()) == 0
        );
        if (configurations.size() != 1 || !hasMatchingConfiguration) {
            throw conflict(
                    "Order item GST code must match one active configuration for today"
            );
        }
    }

    private static BigDecimal requiredSnapshot(BigDecimal amount, String name) {
        if (amount == null || amount.signum() < 0) {
            throw conflict("Order item has an invalid " + name.toLowerCase(Locale.ROOT));
        }
        return money(amount);
    }

    private static String fiscalPeriod(LocalDate date) {
        int startYear = date.getMonthValue() >= Month.APRIL.getValue()
                ? date.getYear()
                : date.getYear() - 1;
        return String.format(
                Locale.ROOT,
                "%04d-%02d",
                startYear,
                Math.floorMod(startYear + 1, 100)
        );
    }

    private static String invoiceNumber(String branchCode, String fiscalPeriod, long sequence) {
        return "INV-" + branchCode + "-" + fiscalPeriod + "-"
                + String.format(Locale.ROOT, "%06d", sequence);
    }

    @Transactional
    public SalesOrderResponse update(
            Long orderId,
            UpdateSalesOrderRequest request,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        requireDraft(order);
        checkVersion(order.getVersion(), request.version(), "Sales order");
        Totals totals = calculateTotals(itemRepository.findBySalesOrderIdOrderByIdAsc(orderId));
        order.updateDraft(
                normalizeNotes(request.notes()),
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        );
        orderRepository.saveAndFlush(order);
        return response(order);
    }

    @Transactional
    public SalesOrderResponse addItem(
            Long orderId,
            AddSalesOrderItemRequest request,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        requireDraft(order);
        Product product = activeProductForBranch(request.productId(), order.getBranchId());
        PricedLine line = priceLine(
                user,
                product,
                request.quantity(),
                request.unitPriceOverride(),
                request.discountType(),
                request.discountValue(),
                request.gstCode()
        );
        SalesOrderItem item = new SalesOrderItem(
                order,
                product,
                product.getSku(),
                product.getName(),
                product.getCategory().name(),
                product.getDescription(),
                product.getMaterial(),
                product.getDimensions(),
                product.getImageUrl(),
                request.quantity(),
                0,
                line.unitPrice(),
                line.priceOverridden(),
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
        recalculate(order, user);
        return response(order);
    }

    @Transactional
    public SalesOrderResponse updateItem(
            Long orderId,
            Long itemId,
            UpdateSalesOrderItemRequest request,
            String username
    ) {
        User user = currentUser(username);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        requireDraft(order);
        SalesOrderItem item = itemRepository.findByIdAndSalesOrderId(itemId, orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sales order item not found"
                ));
        checkVersion(item.getVersion(), request.version(), "Sales order item");
        Product product = activeProductForBranch(request.productId() == null
                ? item.getProduct().getId()
                : request.productId(), order.getBranchId());
        PricedLine line = priceLine(
                user,
                product,
                request.quantity(),
                request.unitPriceOverride(),
                request.discountType(),
                request.discountValue(),
                request.gstCode()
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
                line.priceOverridden(),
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
        recalculate(order, user);
        return response(order);
    }

    @Transactional
    public void removeItem(Long orderId, Long itemId, Long version, String username) {
        User user = currentUser(username);
        SalesOrder order = lockAccessibleOrder(user, orderId);
        requireDraft(order);
        SalesOrderItem item = itemRepository.findByIdAndSalesOrderId(itemId, orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sales order item not found"
                ));
        checkVersion(item.getVersion(), version, "Sales order item");
        if (item.getQuantityFulfilled() > 0) {
            throw conflict("A partially fulfilled order item cannot be removed");
        }
        itemRepository.delete(item);
        itemRepository.flush();
        recalculate(order, user);
    }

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
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only ADMIN may override product selling prices"
            );
        }
        if (quantity <= 0) {
            throw badRequest("Quantity must be greater than zero");
        }
        if (discountType == null || requestedDiscount == null) {
            throw badRequest("Discount type and value are required");
        }
        BigDecimal unitPrice = money(overridePrice == null
                ? product.getSellingPrice()
                : overridePrice);
        BigDecimal grossAmount = money(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        BigDecimal discountValue = money(requestedDiscount);
        BigDecimal discountAmount;

        switch (discountType) {
            case NONE -> {
                if (discountValue.signum() != 0) {
                    throw badRequest("NONE discount type requires a zero discount value");
                }
                discountAmount = BigDecimal.ZERO.setScale(2);
            }
            case FIXED -> {
                if (discountValue.compareTo(grossAmount) > 0) {
                    throw badRequest("Fixed discount cannot exceed the line gross amount");
                }
                discountAmount = discountValue;
            }
            case PERCENTAGE -> {
                if (discountValue.compareTo(ONE_HUNDRED) > 0) {
                    throw badRequest("Percentage discount cannot exceed 100");
                }
                discountAmount = money(grossAmount.multiply(discountValue)
                        .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP));
            }
            default -> throw badRequest("Unsupported discount type");
        }
        BigDecimal taxableAmount = money(grossAmount.subtract(discountAmount));
        String gstCode = requestedGstCode.strip();
        if (gstCode.isEmpty()) {
            throw badRequest("GST code is required");
        }
        List<GstConfiguration> configurations =
                gstConfigurationRepository.findActiveForDate(gstCode, LocalDate.now());
        if (configurations.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active GST configuration applies to the supplied GST code"
            );
        }
        if (configurations.size() != 1) {
            throw conflict("GST code has multiple active configurations for the current date");
        }
        GstConfiguration gst = configurations.get(0);
        BigDecimal gstRate = gst.getRate();
        BigDecimal taxAmount = money(taxableAmount.multiply(gstRate)
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP));
        BigDecimal lineTotal = money(taxableAmount.add(taxAmount));
        return new PricedLine(
                unitPrice,
                overridePrice != null,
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

    private Product activeProductForBranch(Long productId, Long branchId) {
        Product product = productRepository.findByIdForUpdate(productId)
                .filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Active product not found"
                ));
        productBranchInventoryRepository.findByBranchIdAndProductIdForUpdate(branchId, productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Product is not assigned to the requested branch"
                ));
        return product;
    }

    private void validateActiveProductForConfirmation(
            Long productId,
            Long branchId
    ) {
        if (!productRepository.existsByIdAndActiveTrue(productId)) {
            throw badRequest("Active product not found");
        }

        productBranchInventoryRepository
                .findByBranchIdAndProductIdForUpdate(branchId, productId)
                .orElseThrow(() -> badRequest(
                        "Product is not assigned to the requested branch"
                ));
    }

    private void recalculate(SalesOrder order, User user) {
        Totals totals = calculateTotals(
                itemRepository.findBySalesOrderIdOrderByIdAsc(order.getId())
        );
        order.updateDraft(
                order.getNotes(),
                totals.subtotal(),
                totals.discountTotal(),
                totals.taxTotal(),
                totals.grandTotal(),
                user
        );
        orderRepository.saveAndFlush(order);
    }

    private static Totals calculateTotals(List<SalesOrderItem> items) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO;
        BigDecimal taxes = BigDecimal.ZERO;
        for (SalesOrderItem item : items) {
            subtotal = subtotal.add(item.getGrossAmount());
            discounts = discounts.add(item.getDiscountAmount());
            taxes = taxes.add(item.getTaxAmount());
        }
        subtotal = money(subtotal);
        discounts = money(discounts);
        taxes = money(taxes);
        BigDecimal grandTotal = money(subtotal.subtract(discounts).add(taxes));
        return new Totals(subtotal, discounts, taxes, grandTotal);
    }

    private SalesOrderResponse response(SalesOrder order) {
        return SalesOrderResponse.from(
                order,
                itemRepository.findBySalesOrderIdOrderByIdAsc(order.getId())
        );
    }

    private SalesOrder lockAccessibleOrder(User user, Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw badRequest("Sales order ID must be greater than zero");
        }
        SalesOrder order;
        if (user.getRole() == Role.ADMIN) {
            order = orderRepository.findByIdForUpdate(orderId)
                    .orElseThrow(() -> notFound(orderId));
        } else {
            Long branchId = assignedBranchId(user);
            accessibleBranch(user, branchId);
            order = orderRepository.findByIdAndBranchIdForUpdate(orderId, branchId)
                    .orElseThrow(() -> notFound(orderId));
        }
        return order;
    }

    private SalesOrder accessibleOrder(
            User user,
            Long orderId,
            Long requestedBranchId
    ) {
        if (orderId == null || orderId <= 0) {
            throw badRequest("Sales order ID must be greater than zero");
        }
        if (user.getRole() == Role.ADMIN) {
            if (requestedBranchId != null) {
                accessibleBranch(user, requestedBranchId);
                return orderRepository.findByIdAndBranchId(orderId, requestedBranchId)
                        .orElseThrow(() -> notFound(orderId));
            }
            return orderRepository.findById(orderId).orElseThrow(() -> notFound(orderId));
        }
        Long branchId = assignedBranchId(user);
        if (requestedBranchId != null && !branchId.equals(requestedBranchId)) {
            throw forbidden("Access denied for this branch");
        }
        accessibleBranch(user, branchId);
        return orderRepository.findByIdAndBranchId(orderId, branchId)
                .orElseThrow(() -> notFound(orderId));
    }

    private Long authorizedBranchId(User user, Long requestedBranchId) {
        if (user.getRole() == Role.ADMIN) {
            if (requestedBranchId != null) {
                accessibleBranch(user, requestedBranchId);
            }
            return requestedBranchId;
        }
        Long assignedBranchId = assignedBranchId(user);
        if (requestedBranchId != null && !assignedBranchId.equals(requestedBranchId)) {
            throw forbidden("Access denied for this branch");
        }
        accessibleBranch(user, assignedBranchId);
        return assignedBranchId;
    }

    private Branch accessibleBranch(User user, Long branchId) {
        if (branchId == null || branchId <= 0) {
            throw badRequest("Branch ID must be greater than zero");
        }
        if (user.getRole() != Role.ADMIN
                && !Objects.equals(assignedBranchId(user), branchId)) {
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
        if (user.getBranch() == null || user.getBranch().getId() == null) {
            throw forbidden("User is not assigned to a branch");
        }
        return user.getBranch().getId();
    }

    private User currentUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isActive)
                .orElseThrow(() -> forbidden("User not found or inactive"));
    }

    private static void requireDraft(SalesOrder order) {
        if (order.getStatus() != SalesOrderStatus.DRAFT) {
            throw conflict("Only draft sales orders can be edited");
        }
    }

    private static void checkVersion(Long current, Long requested, String resource) {
        if (!Objects.equals(current, requested)) {
            throw conflict(resource + " has been updated by another user");
        }
    }

    private static BigDecimal money(BigDecimal amount) {
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.signum() < 0 || scaled.compareTo(MAX_AMOUNT) > 0) {
            throw badRequest("Calculated amount is outside the supported currency range");
        }
        return scaled;
    }

    private static String normalizeNotes(String notes) {
        return notes == null || notes.isBlank() ? null : notes.strip();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException forbidden(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Sales order not found: " + id);
    }

    private record PricedLine(
            BigDecimal unitPrice,
            boolean priceOverridden,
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
