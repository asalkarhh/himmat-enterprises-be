package com.asalkartechworks.himmat.document;

import com.asalkartechworks.himmat.billing.model.CustomerReceipt;
import com.asalkartechworks.himmat.billing.model.CustomerReceiptComponent;
import com.asalkartechworks.himmat.billing.model.CustomerReturn;
import com.asalkartechworks.himmat.billing.model.InvoiceDisplayFormat;
import com.asalkartechworks.himmat.billing.model.InvoiceStatus;
import com.asalkartechworks.himmat.billing.model.ReceiptAllocation;
import com.asalkartechworks.himmat.billing.model.SalesInvoice;
import com.asalkartechworks.himmat.billing.model.SalesInvoiceLine;
import com.asalkartechworks.himmat.billing.model.SettlementStatus;
import com.asalkartechworks.himmat.billing.repository.CustomerReceiptRepository;
import com.asalkartechworks.himmat.billing.repository.CustomerRefundRepository;
import com.asalkartechworks.himmat.billing.repository.CustomerReturnRepository;
import com.asalkartechworks.himmat.billing.repository.ReceiptAllocationRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceLineRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceRevisionRepository;
import com.asalkartechworks.himmat.document.service.PdfDocumentService;
import com.asalkartechworks.himmat.expense.repository.OperationalExpenseRepository;
import com.asalkartechworks.himmat.party.model.Customer;
import com.asalkartechworks.himmat.party.repository.CustomerRepository;
import com.asalkartechworks.himmat.party.repository.SupplierRepository;
import com.asalkartechworks.himmat.purchase.model.PaymentMethod;
import com.asalkartechworks.himmat.purchase.repository.PurchaseRepository;
import com.asalkartechworks.himmat.purchase.repository.PurchaseReturnRepository;
import com.asalkartechworks.himmat.purchase.repository.SupplierPaymentRepository;
import com.asalkartechworks.himmat.purchase.repository.SupplierRefundRepository;
import com.asalkartechworks.himmat.settings.repository.ShopSettingsRepository;
import com.asalkartechworks.himmat.shared.idempotency.model.BusinessEvent;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

class PdfDocumentServiceTest {

    @SuppressWarnings("unchecked")
    private static <T> T proxyRepo(Class<T> iface, Map<String, Supplier<Object>> handlers) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> {
                    Supplier<Object> h = handlers.get(method.getName());
                    if (h != null) return h.get();
                    if (method.getReturnType() == Optional.class) return Optional.empty();
                    if (method.getReturnType() == List.class) return List.of();
                    return null;
                }
        );
    }

    @Test
    void generateInvoicePdf_includesPaymentStatusHistoryModesAndReturnCredits() throws Exception {
        Customer customer = Customer.builder()
                .id(1L)
                .name("Sumit")
                .phone("9766761763")
                .build();

        SalesInvoice invoice = SalesInvoice.builder()
                .id(7L)
                .invoiceNumber("INV-00007")
                .customer(customer)
                .customerName("Sumit")
                .customerPhone("9766761763")
                .siteName("Mahadik Bunglow")
                .invoiceDate(LocalDate.of(2026, 11, 30))
                .dueDate(LocalDate.of(2026, 12, 30))
                .displayFormat(InvoiceDisplayFormat.NORMAL)
                .status(InvoiceStatus.POSTED)
                .settlementStatus(SettlementStatus.PARTIALLY_PAID)
                .totalDiscountAmount(new BigDecimal("360.00"))
                .totalPayableAmount(new BigDecimal("11700.00"))
                .originalPayableAmount(new BigDecimal("11700.00"))
                .totalReturnedAmount(new BigDecimal("3348.00"))
                .totalAllocatedAmount(new BigDecimal("5000.00"))
                .build();

        SalesInvoiceLine line = SalesInvoiceLine.builder()
                .id(10L)
                .invoice(invoice)
                .productName("5mm")
                .sizeLabel("40mm")
                .quantity(10)
                .unitNetPrice(new BigDecimal("414.00"))
                .lineTotal(new BigDecimal("4140.00"))
                .isActiveInCurrentRevision(true)
                .build();

        BusinessEvent receiptEvent1 = BusinessEvent.builder().id(101L).eventType("CUSTOMER_RECEIPT_CREATE").build();
        BusinessEvent receiptEvent2 = BusinessEvent.builder().id(102L).eventType("CUSTOMER_RECEIPT_CREATE").build();
        BusinessEvent allocCreditEvent = BusinessEvent.builder().id(103L).eventType("CUSTOMER_ALLOCATION_APPLY").build();

        CustomerReceipt directReceipt = CustomerReceipt.builder()
                .id(201L)
                .receiptNumber("RCP-00001")
                .customer(customer)
                .receiptDate(LocalDate.of(2026, 11, 30))
                .totalAmount(new BigDecimal("3500.00"))
                .unallocatedAmount(BigDecimal.ZERO)
                .notes("Counter payment")
                .businessEvent(receiptEvent1)
                .components(List.of(
                        CustomerReceiptComponent.builder()
                                .method(PaymentMethod.CASH)
                                .amount(new BigDecimal("1500.00"))
                                .build(),
                        CustomerReceiptComponent.builder()
                                .method(PaymentMethod.ONLINE)
                                .amount(new BigDecimal("2000.00"))
                                .onlineReference("UTR987654")
                                .build()
                ))
                .build();

        CustomerReceipt advanceReceipt = CustomerReceipt.builder()
                .id(202L)
                .receiptNumber("RCP-00002")
                .customer(customer)
                .receiptDate(LocalDate.of(2026, 11, 25))
                .totalAmount(new BigDecimal("1500.00"))
                .unallocatedAmount(BigDecimal.ZERO)
                .businessEvent(receiptEvent2)
                .components(List.of(
                        CustomerReceiptComponent.builder()
                                .method(PaymentMethod.CASH)
                                .amount(new BigDecimal("1500.00"))
                                .build()
                ))
                .build();

        ReceiptAllocation directAlloc = ReceiptAllocation.builder()
                .id(301L)
                .customerReceipt(directReceipt)
                .invoice(invoice)
                .allocatedAmount(new BigDecimal("3500.00"))
                .businessEvent(receiptEvent1)
                .createdAt(Instant.parse("2026-11-30T08:00:00Z"))
                .build();

        ReceiptAllocation creditAlloc = ReceiptAllocation.builder()
                .id(302L)
                .customerReceipt(advanceReceipt)
                .invoice(invoice)
                .allocatedAmount(new BigDecimal("1500.00"))
                .businessEvent(allocCreditEvent)
                .createdAt(Instant.parse("2026-11-30T10:00:00Z"))
                .build();

        CustomerReturn customerReturn = CustomerReturn.builder()
                .id(401L)
                .returnNumber("CR-00001")
                .invoice(invoice)
                .customer(customer)
                .returnDate(LocalDate.of(2026, 11, 30))
                .totalReturnAmount(new BigDecimal("3348.00"))
                .reason("stock return")
                .build();

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of("findById", () -> Optional.of(invoice))),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of("findByInvoiceId", () -> List.of(line))),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of("findByInvoiceIdOrderByReturnDateAsc", () -> List.of(customerReturn))),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of("findByInvoiceId", () -> List.of(directAlloc, creditAlloc))),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePdf(7L, InvoiceDisplayFormat.NORMAL);

        StringBuilder extracted = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extracted.append(extractor.getTextFromPage(page)).append('\n');
            }
        }
        String normalized = extracted.toString().replaceAll("\\s+", " ");

        assertThat(normalized).contains("Invoice No: INV-00007");
        assertThat(normalized).contains("PARTIALLY PAID");
        assertThat(normalized).contains("Delivery Site: Mahadik Bunglow");
        assertThat(normalized).contains("PAYMENT STATUS & SETTLEMENT SUMMARY");
        assertThat(normalized).contains("PAYMENT HISTORY");
        assertThat(normalized).contains("RCP-00001");
        assertThat(normalized).contains("Direct Payment - Counter payment");
        assertThat(normalized).contains("Cash [Rs. 1500.00], Online (Ref: UTR987654) [Rs. 2000.00]");
        assertThat(normalized).contains("RCP-00002");
        assertThat(normalized).contains("Advance Credit Applied");
        assertThat(normalized).contains("RETURNS & CREDIT NOTES APPLIED");
        assertThat(normalized).contains("CR-00001");
        assertThat(normalized).contains("stock return");
        assertThat(normalized).contains("3352.00");
    }

    @Test
    void generateInvoicePdf_unpaidWithNoAllocationsShowsEmptyHistoryNotice() throws Exception {
        Customer customer = Customer.builder().id(1L).name("Sumit").build();
        SalesInvoice unpaid = SalesInvoice.builder()
                .id(8L)
                .invoiceNumber("INV-00008")
                .customer(customer)
                .customerName("Sumit")
                .invoiceDate(LocalDate.of(2026, 11, 30))
                .dueDate(LocalDate.of(2026, 12, 30))
                .displayFormat(InvoiceDisplayFormat.NORMAL)
                .status(InvoiceStatus.POSTED)
                .settlementStatus(SettlementStatus.UNPAID)
                .totalDiscountAmount(BigDecimal.ZERO)
                .totalPayableAmount(new BigDecimal("2000.00"))
                .originalPayableAmount(new BigDecimal("2000.00"))
                .totalReturnedAmount(BigDecimal.ZERO)
                .totalAllocatedAmount(BigDecimal.ZERO)
                .build();

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of("findById", () -> Optional.of(unpaid))),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of()),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of()),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePdf(8L, InvoiceDisplayFormat.NORMAL);
        StringBuilder extracted = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extracted.append(extractor.getTextFromPage(page)).append('\n');
            }
        }
        String normalized = extracted.toString().replaceAll("\\s+", " ");
        assertThat(normalized).contains("Payment Status: UNPAID");
        assertThat(normalized).contains("No payments or advance credit allocations recorded on this invoice yet.");
        assertThat(normalized).doesNotContain("RETURNS & CREDIT NOTES APPLIED");
    }

    @Test
    void generateInvoicePdf_gstFormatMatchesReferenceTaxInvoiceLayout() throws Exception {
        Customer customer = Customer.builder()
                .id(1L)
                .name("Himmat Enterprises, Vita")
                .gstin("27BILPK5306H1Z7")
                .build();

        SalesInvoice invoice = SalesInvoice.builder()
                .id(9L)
                .invoiceNumber("INV-00009")
                .customer(customer)
                .customerName("Himmat Enterprises, Vita")
                .customerGstin("27BILPK5306H1Z7")
                .invoiceDate(LocalDate.of(2026, 11, 25))
                .dueDate(LocalDate.of(2026, 12, 25))
                .displayFormat(InvoiceDisplayFormat.GST)
                .status(InvoiceStatus.POSTED)
                .settlementStatus(SettlementStatus.UNPAID)
                .totalTaxableAmount(new BigDecimal("1000.00"))
                .totalGstAmount(new BigDecimal("180.00"))
                .extraDiscountAmount(new BigDecimal("30.00"))
                .totalDiscountAmount(new BigDecimal("30.00"))
                .totalPayableAmount(new BigDecimal("1150.00"))
                .originalPayableAmount(new BigDecimal("1150.00"))
                .totalReturnedAmount(BigDecimal.ZERO)
                .totalAllocatedAmount(BigDecimal.ZERO)
                .taxBreakdownAvailable(true)
                .build();

        com.asalkartechworks.himmat.catalog.model.ProductVariant variant =
                com.asalkartechworks.himmat.catalog.model.ProductVariant.builder()
                        .id(50L)
                        .hsnCode("84818020")
                        .build();

        SalesInvoiceLine line = SalesInvoiceLine.builder()
                .id(11L)
                .invoice(invoice)
                .variant(variant)
                .productName("Angle Valve")
                .sizeLabel("Standard")
                .quantity(10)
                .unitNetPrice(new BigDecimal("118.00"))
                .gstRatePct(new BigDecimal("18.00"))
                .taxableAmount(new BigDecimal("1000.00"))
                .taxAmount(new BigDecimal("180.00"))
                .lineTotal(new BigDecimal("1180.00"))
                .taxBreakdownAvailable(true)
                .isActiveInCurrentRevision(true)
                .build();

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of("findById", () -> Optional.of(invoice))),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of("findByInvoiceId", () -> List.of(line))),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of()),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of()),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePdf(9L, InvoiceDisplayFormat.GST);
        StringBuilder extracted = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extracted.append(extractor.getTextFromPage(page)).append('\n');
            }
        }
        String normalized = extracted.toString().replaceAll("\\s+", " ");

        assertThat(normalized).contains("TAX INVOICE");
        assertThat(normalized).contains("Buyer (Bill to)");
        assertThat(normalized).contains("Consignee (Ship to)");
        assertThat(normalized).contains("HSN/SAC");
        assertThat(normalized).contains("84818020");
        assertThat(normalized).contains("18 %");
        assertThat(normalized).contains("Taxable Subtotal1000.00");
        assertThat(normalized).contains("CGST (9%)90.00");
        assertThat(normalized).contains("SGST (9%)90.00");
        assertThat(normalized).contains("Less: Extra Discount-30.00");
        assertThat(normalized).contains("Invoice Total (Rs.)1150.00");
    }

    @Test
    void generateInvoicePreviewPdf_rendersPreviewBillWithGstAndExtraDiscount() throws Exception {
        com.asalkartechworks.himmat.billing.dto.InvoicePreviewResponseDto preview =
                com.asalkartechworks.himmat.billing.dto.InvoicePreviewResponseDto.builder()
                        .customerId(1L)
                        .customerName("Saurabh")
                        .displayFormat(InvoiceDisplayFormat.GST)
                        .lines(List.of(
                                com.asalkartechworks.himmat.billing.dto.InvoicePreviewLineDto.builder()
                                        .productName("5mm")
                                        .sizeLabel("40mm")
                                        .hsnCode("3917")
                                        .gstRatePct(new BigDecimal("18.00"))
                                        .quantity(10)
                                        .unitNetPrice(new BigDecimal("414.00"))
                                        .taxableAmount(new BigDecimal("3508.47"))
                                        .taxAmount(new BigDecimal("631.53"))
                                        .lineTotal(new BigDecimal("4140.00"))
                                        .build()
                        ))
                        .totalTaxableAmount(new BigDecimal("3508.47"))
                        .totalTaxAmount(new BigDecimal("631.53"))
                        .extraDiscountAmount(new BigDecimal("40.00"))
                        .totalDiscountAmount(new BigDecimal("400.00"))
                        .totalPayableAmount(new BigDecimal("4100.00"))
                        .taxBreakdownAvailable(true)
                        .build();

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of()),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of()),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of()),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePreviewPdf(preview, LocalDate.of(2026, 12, 10), "Preview note");
        StringBuilder extracted = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extracted.append(extractor.getTextFromPage(page)).append('\n');
            }
        }
        String normalized = extracted.toString().replaceAll("\\s+", " ");
        assertThat(normalized).contains("TAX INVOICE (PREVIEW)");
        assertThat(normalized).contains("Taxable Subtotal3508.47");
        assertThat(normalized).contains("Less: Extra Discount-40.00");
        assertThat(normalized).contains("Invoice Total (Rs.)4100.00");
    }

    @Test
    void generateQuotationPdf_usesQuotationHeaderAndOmitsSettlementDue() throws Exception {
        Customer customer = Customer.builder().id(1L).name("Builder Test").phone("9876543210").build();
        SalesInvoice quotation = SalesInvoice.builder()
                .id(8L)
                .invoiceNumber("Q-00008")
                .customer(customer)
                .customerName("Builder Test")
                .customerPhone("9876543210")
                .invoiceDate(LocalDate.of(2026, 12, 10))
                .dueDate(LocalDate.of(2027, 1, 9))
                .displayFormat(InvoiceDisplayFormat.NORMAL)
                .status(InvoiceStatus.QUOTATION)
                .settlementStatus(SettlementStatus.UNPAID)
                .totalDiscountAmount(BigDecimal.ZERO)
                .totalPayableAmount(new BigDecimal("2500.00"))
                .originalPayableAmount(new BigDecimal("2500.00"))
                .totalAllocatedAmount(BigDecimal.ZERO)
                .build();
        SalesInvoiceLine line = SalesInvoiceLine.builder()
                .id(12L)
                .invoice(quotation)
                .productName("2.5mm")
                .sizeLabel("round")
                .quantity(5)
                .unitNetPrice(new BigDecimal("500.00"))
                .lineTotal(new BigDecimal("2500.00"))
                .isActiveInCurrentRevision(true)
                .build();

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of("findById", () -> Optional.of(quotation))),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of("findByInvoiceId", () -> List.of(line))),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of()),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of()),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePdf(8L, InvoiceDisplayFormat.NORMAL);
        StringBuilder extracted = new StringBuilder();
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                extracted.append(extractor.getTextFromPage(page)).append('\n');
            }
        }
        String normalized = extracted.toString().replaceAll("\\s+", " ");
        assertThat(normalized).contains("QUOTATION");
        assertThat(normalized).contains("Quotation No: Q-00008");
        assertThat(normalized).contains("Status: QUOTATION (Estimate)");
        assertThat(normalized).doesNotContain("Balance Due:");
        assertThat(normalized).doesNotContain("PAYMENT STATUS & SETTLEMENT SUMMARY");
        assertThat(normalized).doesNotContain("Continue to page number");
    }

    @Test
    void generateInvoicePdf_multiPagePlacesContinuationAtBottomAndTotalsAndPaymentAtEndOnly() throws Exception {
        Customer customer = Customer.builder().id(1L).name("Contractor Corp").phone("9876543210").build();
        SalesInvoice invoice = SalesInvoice.builder()
                .id(99L)
                .invoiceNumber("INV-00099")
                .customer(customer)
                .customerName("Contractor Corp")
                .customerPhone("9876543210")
                .invoiceDate(LocalDate.of(2026, 12, 10))
                .dueDate(LocalDate.of(2027, 1, 9))
                .displayFormat(InvoiceDisplayFormat.GST)
                .status(InvoiceStatus.POSTED)
                .settlementStatus(SettlementStatus.UNPAID)
                .totalTaxableAmount(new BigDecimal("40000.00"))
                .totalGstAmount(new BigDecimal("7200.00"))
                .totalDiscountAmount(BigDecimal.ZERO)
                .totalPayableAmount(new BigDecimal("47200.00"))
                .originalPayableAmount(new BigDecimal("47200.00"))
                .totalAllocatedAmount(BigDecimal.ZERO)
                .build();

        List<SalesInvoiceLine> manyLines = new java.util.ArrayList<>();
        for (int i = 1; i <= 45; i++) {
            manyLines.add(SalesInvoiceLine.builder()
                    .id((long) i)
                    .invoice(invoice)
                    .lineIndex(i)
                    .productName("Heavy Duty PVC Pipe Item #" + i)
                    .sizeLabel("Size " + i + "mm")
                    .gstRatePct(new BigDecimal("18.00"))
                    .quantity(1)
                    .unitNetPrice(new BigDecimal("1048.89"))
                    .taxableAmount(new BigDecimal("888.89"))
                    .taxAmount(new BigDecimal("160.00"))
                    .lineTotal(new BigDecimal("1048.89"))
                    .isActiveInCurrentRevision(true)
                    .build());
        }

        PdfDocumentService pdfDocumentService = new PdfDocumentService(
                proxyRepo(ShopSettingsRepository.class, Map.of()),
                proxyRepo(SalesInvoiceRepository.class, Map.of("findById", () -> Optional.of(invoice))),
                proxyRepo(SalesInvoiceLineRepository.class, Map.of("findByInvoiceId", () -> manyLines)),
                proxyRepo(SalesInvoiceRevisionRepository.class, Map.of()),
                proxyRepo(CustomerReturnRepository.class, Map.of()),
                proxyRepo(CustomerReceiptRepository.class, Map.of()),
                proxyRepo(ReceiptAllocationRepository.class, Map.of()),
                proxyRepo(CustomerRefundRepository.class, Map.of()),
                proxyRepo(PurchaseRepository.class, Map.of()),
                proxyRepo(PurchaseReturnRepository.class, Map.of()),
                proxyRepo(SupplierPaymentRepository.class, Map.of()),
                proxyRepo(SupplierRefundRepository.class, Map.of()),
                proxyRepo(OperationalExpenseRepository.class, Map.of()),
                proxyRepo(CustomerRepository.class, Map.of()),
                proxyRepo(SupplierRepository.class, Map.of()),
                null,
                null
        );

        byte[] pdfBytes = pdfDocumentService.generateInvoicePdf(99L, InvoiceDisplayFormat.GST);
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            int numPages = reader.getNumberOfPages();
            assertThat(numPages).isGreaterThanOrEqualTo(2);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            String page1 = extractor.getTextFromPage(1).replaceAll("\\s+", " ");
            String lastPage = extractor.getTextFromPage(numPages).replaceAll("\\s+", " ");

            assertThat(page1).contains("Page 1 of " + numPages);
            assertThat(page1).contains("Continue to page number 2");
            assertThat(page1).doesNotContain("Invoice Total (Rs.)");
            assertThat(page1).doesNotContain("PAYMENT STATUS & SETTLEMENT SUMMARY");

            assertThat(lastPage).contains("Page " + numPages + " of " + numPages);
            assertThat(lastPage).contains("Invoice Total (Rs.)47200.00");
            assertThat(lastPage).contains("PAYMENT STATUS & SETTLEMENT SUMMARY");
            assertThat(lastPage).contains("PAYMENT HISTORY");
            assertThat(lastPage).doesNotContain("Continue to page number");
        }
    }
}
