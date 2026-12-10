package com.asalkartechworks.himmat.document.service;

import com.asalkartechworks.himmat.billing.dto.CustomerLedgerStatementDto;
import com.asalkartechworks.himmat.billing.dto.InvoicePreviewResponseDto;
import com.asalkartechworks.himmat.billing.model.CustomerReceipt;
import com.asalkartechworks.himmat.billing.model.CustomerReceiptComponent;
import com.asalkartechworks.himmat.billing.model.CustomerRefund;
import com.asalkartechworks.himmat.billing.model.CustomerRefundComponent;
import com.asalkartechworks.himmat.billing.model.CustomerReturn;
import com.asalkartechworks.himmat.billing.model.CustomerReturnLine;
import com.asalkartechworks.himmat.billing.model.InvoiceDisplayFormat;
import com.asalkartechworks.himmat.billing.model.InvoiceStatus;
import com.asalkartechworks.himmat.billing.model.ReceiptAllocation;
import com.asalkartechworks.himmat.billing.model.SalesInvoice;
import com.asalkartechworks.himmat.billing.model.SalesInvoiceLine;
import com.asalkartechworks.himmat.billing.model.SalesInvoiceRevision;
import com.asalkartechworks.himmat.billing.model.SalesInvoiceRevisionLine;
import com.asalkartechworks.himmat.billing.model.SettlementStatus;
import com.asalkartechworks.himmat.billing.repository.CustomerReceiptRepository;
import com.asalkartechworks.himmat.billing.repository.CustomerRefundRepository;
import com.asalkartechworks.himmat.billing.repository.CustomerReturnRepository;
import com.asalkartechworks.himmat.billing.repository.ReceiptAllocationRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceLineRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceRepository;
import com.asalkartechworks.himmat.billing.repository.SalesInvoiceRevisionRepository;
import com.asalkartechworks.himmat.billing.service.CustomerLedgerService;
import com.asalkartechworks.himmat.common.errors.ResourceNotFoundException;
import com.asalkartechworks.himmat.common.time.BusinessClock;
import com.asalkartechworks.himmat.expense.model.OperationalExpense;
import com.asalkartechworks.himmat.expense.model.OperationalExpenseComponent;
import com.asalkartechworks.himmat.expense.repository.OperationalExpenseRepository;
import com.asalkartechworks.himmat.party.model.Customer;
import com.asalkartechworks.himmat.party.model.Supplier;
import com.asalkartechworks.himmat.party.repository.CustomerRepository;
import com.asalkartechworks.himmat.party.repository.SupplierRepository;
import com.asalkartechworks.himmat.purchase.dto.SupplierLedgerStatementDto;
import com.asalkartechworks.himmat.purchase.model.PaymentComponent;
import com.asalkartechworks.himmat.purchase.model.PaymentMethod;
import com.asalkartechworks.himmat.purchase.model.Purchase;
import com.asalkartechworks.himmat.purchase.model.PurchaseLine;
import com.asalkartechworks.himmat.purchase.model.PurchaseReturn;
import com.asalkartechworks.himmat.purchase.model.PurchaseReturnLine;
import com.asalkartechworks.himmat.purchase.model.SupplierPayment;
import com.asalkartechworks.himmat.purchase.model.SupplierRefund;
import com.asalkartechworks.himmat.purchase.repository.PurchaseRepository;
import com.asalkartechworks.himmat.purchase.repository.PurchaseReturnRepository;
import com.asalkartechworks.himmat.purchase.repository.SupplierPaymentRepository;
import com.asalkartechworks.himmat.purchase.repository.SupplierRefundRepository;
import com.asalkartechworks.himmat.purchase.service.SupplierLedgerService;
import com.asalkartechworks.himmat.settings.model.ShopSettings;
import com.asalkartechworks.himmat.settings.repository.ShopSettingsRepository;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PdfDocumentService {

    private final ShopSettingsRepository shopSettingsRepository;
    private final SalesInvoiceRepository salesInvoiceRepository;
    private final SalesInvoiceLineRepository salesInvoiceLineRepository;
    private final SalesInvoiceRevisionRepository salesInvoiceRevisionRepository;
    private final CustomerReturnRepository customerReturnRepository;
    private final CustomerReceiptRepository customerReceiptRepository;
    private final ReceiptAllocationRepository receiptAllocationRepository;
    private final CustomerRefundRepository customerRefundRepository;

    private final PurchaseRepository purchaseRepository;
    private final PurchaseReturnRepository purchaseReturnRepository;
    private final SupplierPaymentRepository supplierPaymentRepository;
    private final SupplierRefundRepository supplierRefundRepository;

    private final OperationalExpenseRepository operationalExpenseRepository;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final CustomerLedgerService customerLedgerService;
    private final SupplierLedgerService supplierLedgerService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    private static final Color HEADER_BG = new Color(240, 240, 240);
    private static final Color ALT_ROW_BG = new Color(250, 250, 250);

    // Font definitions
    private static final Font FONT_SHOP_NAME = new Font(Font.HELVETICA, 16, Font.BOLD, Color.BLACK);
    private static final Font FONT_DOC_TITLE = new Font(Font.HELVETICA, 13, Font.BOLD, new Color(40, 40, 40));
    private static final Font FONT_HEADER = new Font(Font.HELVETICA, 9, Font.BOLD, Color.BLACK);
    private static final Font FONT_BODY = new Font(Font.HELVETICA, 9, Font.NORMAL, Color.DARK_GRAY);
    private static final Font FONT_BODY_BOLD = new Font(Font.HELVETICA, 9, Font.BOLD, Color.BLACK);
    private static final Font FONT_MUTED = new Font(Font.HELVETICA, 8, Font.NORMAL, Color.GRAY);

    @Transactional(readOnly = true)
    public String getInvoicePdfFilename(Long invoiceId) {
        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        String invNum = invoice.getInvoiceNumber();
        if (invNum != null && !invNum.isBlank()) {
            return invNum.replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";
        }
        return "invoice-" + invoiceId + ".pdf";
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoicePdf(Long invoiceId, InvoiceDisplayFormat requestedFormat) {
        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        List<SalesInvoiceLine> lines = salesInvoiceLineRepository.findByInvoiceId(invoiceId);
        List<ReceiptAllocation> allocations = receiptAllocationRepository.findByInvoiceId(invoiceId).stream()
                .sorted(Comparator.comparing(ReceiptAllocation::getId))
                .toList();
        List<CustomerReturn> returns = customerReturnRepository.findByInvoiceIdOrderByReturnDateAsc(invoiceId);
        ShopSettings settings = getShopSettings();

        InvoiceDisplayFormat format = requestedFormat != null ? requestedFormat : invoice.getDisplayFormat();
        boolean isGst = (format == InvoiceDisplayFormat.GST);
        boolean isQuotation = (invoice.getStatus() == InvoiceStatus.QUOTATION);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 52);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new ContinuationFooterPageEvent());
        document.open();

        String docTitle = isQuotation
                ? (isGst ? "QUOTATION (TAX)" : "QUOTATION")
                : (isGst ? "TAX INVOICE" : "INVOICE");
        String docLabel = isQuotation ? "Quotation No: " : "Invoice No: ";
        addHeaderSection(document, settings, docTitle, docLabel, invoice.getInvoiceNumber(), invoice.getInvoiceDate());
        if (isGst) {
            addGstInvoicePartySection(document, invoice);
        } else {
            addInvoicePartySection(document, invoice);
        }

        // Line items table
        List<PdfInvoiceRow> rows = lines.stream()
                .filter(l -> l.isActiveInCurrentRevision() && l.getQuantity() != null && l.getQuantity() > 0)
                .map(l -> new PdfInvoiceRow(
                        l.getProductName(),
                        l.getSizeLabel(),
                        l.getVariant() != null ? l.getVariant().getHsnCode() : null,
                        l.getGstRatePct(),
                        l.getQuantity(),
                        l.getUnitNetPrice(),
                        l.getTaxableAmount(),
                        l.getTaxAmount(),
                        l.getLineTotal()
                ))
                .toList();

        addInvoiceLineItemsTable(
                document,
                isGst,
                isQuotation,
                rows,
                invoice.getTotalTaxableAmount(),
                invoice.getTotalGstAmount(),
                invoice.getExtraDiscountAmount(),
                invoice.getTotalDiscountAmount(),
                invoice.getTotalPayableAmount()
        );

        if (!isQuotation) {
            // Settlement & Balance Summary
            addInvoiceSettlementSummary(document, invoice);

            // Payment & Credit Allocation History
            addInvoicePaymentHistory(document, invoice, allocations);

            // Returns & Credit Notes Applied (when present)
            if (!returns.isEmpty()) {
                addInvoiceReturnHistory(document, invoice, returns);
            }

            addFooterNote(document, "Thank you for your business!");
        } else {
            if (invoice.getNotes() != null && !invoice.getNotes().isBlank()) {
                Paragraph notesPara = new Paragraph("Notes: " + invoice.getNotes().trim(), FONT_MUTED);
                notesPara.setSpacingAfter(8);
                document.add(notesPara);
            }
            addFooterNote(document, "Quotation / Estimate Only — Present " + invoice.getInvoiceNumber() + " to confirm and convert into an official invoice.");
        }
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoicePreviewPdf(InvoicePreviewResponseDto preview, LocalDate invoiceDate, String notes) {
        ShopSettings settings = getShopSettings();
        Customer customer = preview.getCustomerId() != null
                ? customerRepository.findById(preview.getCustomerId()).orElse(null)
                : null;
        boolean isGst = (preview.getDisplayFormat() == InvoiceDisplayFormat.GST);
        boolean isQuotationPreview = preview.getEstimatedInvoiceNumber() != null
                && preview.getEstimatedInvoiceNumber().startsWith("Q-");
        LocalDate effectiveDate = invoiceDate != null ? invoiceDate : LocalDate.now(BusinessClock.BUSINESS_ZONE);

        SalesInvoice syntheticInvoice = SalesInvoice.builder()
                .invoiceNumber("PREVIEW")
                .status(isQuotationPreview ? InvoiceStatus.QUOTATION : InvoiceStatus.POSTED)
                .customer(customer)
                .customerName(preview.getCustomerName())
                .customerPhone(customer != null ? customer.getPhone() : null)
                .customerGstin(customer != null ? customer.getGstin() : null)
                .siteName(preview.getSiteName())
                .invoiceDate(effectiveDate)
                .dueDate(effectiveDate.plusDays(30))
                .displayFormat(preview.getDisplayFormat())
                .totalTaxableAmount(preview.getTotalTaxableAmount())
                .totalGstAmount(preview.getTotalTaxAmount())
                .extraDiscountAmount(preview.getExtraDiscountAmount() != null ? preview.getExtraDiscountAmount() : BigDecimal.ZERO)
                .totalDiscountAmount(preview.getTotalDiscountAmount())
                .totalPayableAmount(preview.getTotalPayableAmount())
                .build();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 52);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new ContinuationFooterPageEvent());
        document.open();

        String previewDocNum = (preview.getEstimatedInvoiceNumber() != null && !preview.getEstimatedInvoiceNumber().isBlank())
                ? preview.getEstimatedInvoiceNumber() + " (Est.)"
                : "DRAFT / PREVIEW";
        String previewTitle = isQuotationPreview
                ? (isGst ? "QUOTATION (TAX PREVIEW)" : "QUOTATION (PREVIEW)")
                : (isGst ? "TAX INVOICE (PREVIEW)" : "INVOICE (PREVIEW)");
        String previewLabel = isQuotationPreview ? "Quotation No: " : "Invoice No: ";
        addHeaderSection(document, settings, previewTitle, previewLabel, previewDocNum, effectiveDate);
        if (isGst) {
            addGstInvoicePartySection(document, syntheticInvoice);
        } else {
            addInvoicePartySection(document, syntheticInvoice);
        }

        List<PdfInvoiceRow> rows = preview.getLines().stream()
                .map(l -> new PdfInvoiceRow(
                        l.getProductName(),
                        l.getSizeLabel(),
                        l.getHsnCode(),
                        l.getGstRatePct(),
                        l.getQuantity(),
                        l.getUnitNetPrice(),
                        l.getTaxableAmount(),
                        l.getTaxAmount(),
                        l.getLineTotal()
                ))
                .toList();

        addInvoiceLineItemsTable(
                document,
                isGst,
                isQuotationPreview,
                rows,
                preview.getTotalTaxableAmount(),
                preview.getTotalTaxAmount(),
                preview.getExtraDiscountAmount(),
                preview.getTotalDiscountAmount(),
                preview.getTotalPayableAmount()
        );

        if (notes != null && !notes.isBlank()) {
            Paragraph notesPara = new Paragraph("Notes: " + notes.trim(), FONT_MUTED);
            notesPara.setSpacingAfter(8);
            document.add(notesPara);
        }

        addFooterNote(document, "Preview Bill (Not yet posted). Thank you for your business!");
        document.close();
        return out.toByteArray();
    }

    private record PdfInvoiceRow(
            String productName,
            String sizeLabel,
            String hsnCode,
            BigDecimal gstRatePct,
            Integer quantity,
            BigDecimal unitNetPrice,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal lineTotal
    ) {}

    private void addInvoiceLineItemsTable(Document document,
                                          boolean isGst,
                                          boolean isQuotation,
                                          List<PdfInvoiceRow> rows,
                                          BigDecimal headerTotalTaxable,
                                          BigDecimal headerTotalGst,
                                          BigDecimal extraDiscount,
                                          BigDecimal totalDiscount,
                                          BigDecimal totalPayable) {
        String grandTotalLabel = isQuotation ? "Quotation Total (Rs.)" : "Invoice Total (Rs.)";
        if (isGst) {
            float[] widths = {1.0f, 4.4f, 1.8f, 1.3f, 1.5f, 1.8f, 0.9f, 2.3f};
            PdfPTable table = createTable(widths);
            table.setHeaderRows(1);
            table.setSpacingAfter(0);
            addHeaderCell(table, "Sl");
            addHeaderCell(table, "Description of Goods");
            addHeaderCell(table, "HSN/SAC");
            addHeaderCell(table, "GST Rate");
            addHeaderCell(table, "Quantity");
            addHeaderCell(table, "Rate");
            addHeaderCell(table, "per");
            addHeaderCell(table, "Amount");

            int idx = 1;
            BigDecimal computedTaxableSum = BigDecimal.ZERO;
            BigDecimal computedGstSum = BigDecimal.ZERO;
            java.util.Set<BigDecimal> distinctRates = new java.util.HashSet<>();

            for (PdfInvoiceRow line : rows) {
                String desc = line.productName();
                if (line.sizeLabel() != null && !line.sizeLabel().isBlank()) {
                    desc = desc + " (" + line.sizeLabel() + ")";
                }
                String hsn = (line.hsnCode() != null && !line.hsnCode().isBlank()) ? line.hsnCode() : "-";
                String gstRateLabel = line.gstRatePct() != null
                        ? line.gstRatePct().stripTrailingZeros().toPlainString() + " %"
                        : "-";
                if (line.gstRatePct() != null) {
                    distinctRates.add(line.gstRatePct().stripTrailingZeros());
                }

                BigDecimal lineTaxable = line.taxableAmount() != null ? line.taxableAmount() : line.lineTotal();
                BigDecimal lineTax = line.taxAmount() != null ? line.taxAmount() : BigDecimal.ZERO;
                computedTaxableSum = computedTaxableSum.add(lineTaxable);
                computedGstSum = computedGstSum.add(lineTax);

                BigDecimal exclUnitRate = (line.quantity() != null && line.quantity() > 0)
                        ? lineTaxable.divide(BigDecimal.valueOf(line.quantity()), 2, java.math.RoundingMode.HALF_UP)
                        : line.unitNetPrice();

                addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
                addCell(table, desc, Element.ALIGN_LEFT);
                addCell(table, hsn, Element.ALIGN_CENTER);
                addCell(table, gstRateLabel, Element.ALIGN_CENTER);
                addCell(table, line.quantity() + " PCS", Element.ALIGN_RIGHT);
                addCell(table, formatMoney(exclUnitRate), Element.ALIGN_RIGHT);
                addCell(table, "PCS", Element.ALIGN_CENTER);
                addCell(table, formatMoney(lineTaxable), Element.ALIGN_RIGHT);
            }
            document.add(table);

            BigDecimal totalTaxable = headerTotalTaxable != null ? headerTotalTaxable : computedTaxableSum;
            BigDecimal totalGst = headerTotalGst != null ? headerTotalGst : computedGstSum;
            BigDecimal cgst = totalGst.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP);
            BigDecimal sgst = totalGst.subtract(cgst);

            String halfRateSuffix = "";
            if (distinctRates.size() == 1) {
                BigDecimal singleHalf = distinctRates.iterator().next().divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
                halfRateSuffix = " (" + singleHalf.toPlainString() + "%)";
            }

            // Totals placed once at the very end of the item list and kept together
            PdfPTable summaryTable = createTable(widths);
            summaryTable.setSpacingBefore(0);
            summaryTable.setSpacingAfter(12);
            summaryTable.setKeepTogether(true);
            addSummaryRow(summaryTable, "Taxable Subtotal", formatMoney(totalTaxable), 7);
            addSummaryRow(summaryTable, "CGST" + halfRateSuffix, formatMoney(cgst), 7);
            addSummaryRow(summaryTable, "SGST" + halfRateSuffix, formatMoney(sgst), 7);
            if (extraDiscount != null && extraDiscount.compareTo(BigDecimal.ZERO) > 0) {
                addSummaryRow(summaryTable, "Less: Extra Discount", "-" + formatMoney(extraDiscount), 7);
            }
            addGrandTotalRow(summaryTable, grandTotalLabel, formatMoney(totalPayable), 7);
            document.add(summaryTable);
        } else {
            float[] widths = {1.5f, 6.5f, 2.5f, 1.5f, 2.5f, 2.5f};
            PdfPTable table = createTable(widths);
            table.setHeaderRows(1);
            table.setSpacingAfter(0);
            addHeaderCell(table, "#");
            addHeaderCell(table, "Item Description");
            addHeaderCell(table, "Size");
            addHeaderCell(table, "Qty");
            addHeaderCell(table, "Unit Net (Rs.)");
            addHeaderCell(table, "Total (Rs.)");

            int idx = 1;
            for (PdfInvoiceRow line : rows) {
                addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
                addCell(table, line.productName(), Element.ALIGN_LEFT);
                addCell(table, line.sizeLabel(), Element.ALIGN_LEFT);
                addCell(table, String.valueOf(line.quantity()), Element.ALIGN_CENTER);
                addCell(table, formatMoney(line.unitNetPrice()), Element.ALIGN_RIGHT);
                addCell(table, formatMoney(line.lineTotal()), Element.ALIGN_RIGHT);
            }
            document.add(table);

            BigDecimal extraDisc = extraDiscount != null ? extraDiscount : BigDecimal.ZERO;
            BigDecimal totalDisc = totalDiscount != null ? totalDiscount : BigDecimal.ZERO;
            BigDecimal itemDisc = totalDisc.subtract(extraDisc).max(BigDecimal.ZERO);

            // Totals placed once at the very end of the item list and kept together
            PdfPTable summaryTable = createTable(widths);
            summaryTable.setSpacingBefore(0);
            summaryTable.setSpacingAfter(12);
            summaryTable.setKeepTogether(true);
            if (itemDisc.compareTo(BigDecimal.ZERO) > 0) {
                addSummaryRow(summaryTable, extraDisc.compareTo(BigDecimal.ZERO) > 0 ? "Item Discount" : "Total Discount", "-" + formatMoney(itemDisc), 5);
            }
            if (extraDisc.compareTo(BigDecimal.ZERO) > 0) {
                addSummaryRow(summaryTable, "Extra Discount", "-" + formatMoney(extraDisc), 5);
            }
            addGrandTotalRow(summaryTable, grandTotalLabel, formatMoney(totalPayable), 5);
            document.add(summaryTable);
        }
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoiceRevisionPdf(Long invoiceId, Long revisionId) {
        SalesInvoice invoice = salesInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        SalesInvoiceRevision revision = salesInvoiceRevisionRepository.findById(revisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Revision not found: " + revisionId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        LocalDate revDate = LocalDate.ofInstant(revision.getCreatedAt(), BusinessClock.BUSINESS_ZONE);
        addHeaderSection(document, settings, "INVOICE REVISION #" + revision.getRevisionNumber(),
                "Invoice No: ", invoice.getInvoiceNumber() + "-R" + revision.getRevisionNumber(), revDate);
        addCustomerPartySection(document, invoice.getCustomer(), invoice.getCustomerName(), invoice.getInvoiceDate(), invoice.getDueDate());

        Paragraph reasonPara = new Paragraph("Revision Reason: " + revision.getReason(), FONT_BODY_BOLD);
        reasonPara.setSpacingAfter(10);
        document.add(reasonPara);

        float[] widths = {1f, 4.5f, 2f, 1.5f, 1.5f, 1.5f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Item");
        addHeaderCell(table, "Change");
        addHeaderCell(table, "Prev Qty");
        addHeaderCell(table, "New Qty");
        addHeaderCell(table, "Delta Qty");
        addHeaderCell(table, "Prev Total (₹)");
        addHeaderCell(table, "New Total (₹)");

        int idx = 1;
        for (SalesInvoiceRevisionLine line : revision.getLines()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, line.getInvoiceLine().getProductName(), Element.ALIGN_LEFT);
            addCell(table, line.getChangeType().name(), Element.ALIGN_CENTER);
            addCell(table, String.valueOf(line.getPreviousQuantity() != null ? line.getPreviousQuantity() : 0), Element.ALIGN_CENTER);
            addCell(table, String.valueOf(line.getNewQuantity() != null ? line.getNewQuantity() : 0), Element.ALIGN_CENTER);
            addCell(table, String.valueOf(line.getDeltaQuantity()), Element.ALIGN_CENTER);
            addCell(table, formatMoney(line.getPreviousLineTotal()), Element.ALIGN_RIGHT);
            addCell(table, formatMoney(line.getNewLineTotal()), Element.ALIGN_RIGHT);
        }

        addSummaryRow(table, "Previous Invoice Payable", formatMoney(revision.getPreviousTotalPayable()), 7);
        addSummaryRow(table, "Revision Delta Amount", formatMoney(revision.getDeltaPayableAmount()), 7);
        addGrandTotalRow(table, "New Invoice Payable", formatMoney(revision.getNewTotalPayable()), 7);
        document.add(table);

        addFooterNote(document, "Document reflects revision amendment to " + invoice.getInvoiceNumber());
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateCustomerReceiptPdf(Long receiptId) {
        CustomerReceipt receipt = customerReceiptRepository.findById(receiptId)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found: " + receiptId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "PAYMENT RECEIPT", receipt.getReceiptNumber(), receipt.getReceiptDate());
        addCustomerPartySection(document, receipt.getCustomer(), receipt.getCustomer().getName(), receipt.getReceiptDate(), null);

        float[] widths = {1f, 3f, 4f, 4f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Payment Method");
        addHeaderCell(table, "Online / Check Reference");
        addHeaderCell(table, "Amount (₹)");

        int idx = 1;
        for (CustomerReceiptComponent comp : receipt.getComponents()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, comp.getMethod().name(), Element.ALIGN_LEFT);
            addCell(table, comp.getOnlineReference() != null ? comp.getOnlineReference() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(comp.getAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Received", formatMoney(receipt.getTotalAmount()), 3);
        addSummaryRow(table, "Allocated to Invoices", formatMoney(receipt.getTotalAmount().subtract(receipt.getUnallocatedAmount())), 3);
        addSummaryRow(table, "Available Advance Balance", formatMoney(receipt.getUnallocatedAmount()), 3);
        document.add(table);

        addFooterNote(document, "Official payment receipt. Thank you for your payment.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateCustomerReturnPdf(Long returnId) {
        CustomerReturn customerReturn = customerReturnRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found: " + returnId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "CUSTOMER RETURN CREDIT NOTE", customerReturn.getReturnNumber(), customerReturn.getReturnDate());
        addCustomerPartySection(document, customerReturn.getCustomer(), customerReturn.getCustomer().getName(), customerReturn.getReturnDate(), null);

        Paragraph invRef = new Paragraph("Linked Invoice: " + customerReturn.getInvoice().getInvoiceNumber() +
                " | Reason: " + (customerReturn.getReason() != null ? customerReturn.getReason() : "None"), FONT_BODY_BOLD);
        invRef.setSpacingAfter(10);
        document.add(invRef);

        float[] widths = {1f, 5f, 2f, 1.5f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Returned Item");
        addHeaderCell(table, "Size");
        addHeaderCell(table, "Returned Qty");
        addHeaderCell(table, "Unit Net (₹)");
        addHeaderCell(table, "Credit Total (₹)");

        int idx = 1;
        for (CustomerReturnLine line : customerReturn.getLines()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, line.getInvoiceLine().getProductName(), Element.ALIGN_LEFT);
            addCell(table, line.getInvoiceLine().getSizeLabel(), Element.ALIGN_LEFT);
            addCell(table, String.valueOf(line.getReturnedQuantity()), Element.ALIGN_CENTER);
            addCell(table, formatMoney(line.getUnitPrice()), Element.ALIGN_RIGHT);
            addCell(table, formatMoney(line.getTotalAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Credit Amount", formatMoney(customerReturn.getTotalReturnAmount()), 5);
        document.add(table);

        addFooterNote(document, "Credit has been credited to customer ledger.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateCustomerRefundPdf(Long refundId) {
        CustomerRefund refund = customerRefundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund not found: " + refundId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "CUSTOMER REFUND VOUCHER", refund.getRefundNumber(), refund.getRefundDate());
        addCustomerPartySection(document, refund.getCustomer(), refund.getCustomer().getName(), refund.getRefundDate(), null);

        Paragraph reasonPara = new Paragraph("Refund Reason: " + refund.getReason(), FONT_BODY_BOLD);
        reasonPara.setSpacingAfter(10);
        document.add(reasonPara);

        float[] widths = {1f, 3f, 4f, 4f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Payment Method");
        addHeaderCell(table, "Reference");
        addHeaderCell(table, "Refund Amount (₹)");

        int idx = 1;
        for (CustomerRefundComponent comp : refund.getComponents()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, comp.getMethod().name(), Element.ALIGN_LEFT);
            addCell(table, comp.getOnlineReference() != null ? comp.getOnlineReference() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(comp.getAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Refund Paid Out", formatMoney(refund.getTotalAmount()), 3);
        document.add(table);

        addFooterNote(document, "Refund processed from available advances/credits.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generatePurchasePdf(Long purchaseId) {
        Purchase purchase = purchaseRepository.findById(purchaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase not found: " + purchaseId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "INWARD PURCHASE BILL", purchase.getPurchaseNumber(), purchase.getPurchaseDate());
        addSupplierPartySection(document, purchase.getSupplier(), purchase.getSupplierName(), purchase.getPurchaseDate(), purchase.getSupplierInvoiceNumber());

        float[] widths = {1f, 5.5f, 2f, 1.5f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Item Description");
        addHeaderCell(table, "Size");
        addHeaderCell(table, "Qty");
        addHeaderCell(table, "Cost Excl Tax (₹)");
        addHeaderCell(table, "Total (₹)");

        int idx = 1;
        for (PurchaseLine line : purchase.getLines()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, line.getProductName(), Element.ALIGN_LEFT);
            addCell(table, line.getSizeLabel(), Element.ALIGN_LEFT);
            addCell(table, String.valueOf(line.getQuantity()), Element.ALIGN_CENTER);
            addCell(table, formatMoney(line.getNetUnitCost() != null ? line.getNetUnitCost() : line.getGrossUnitCost()), Element.ALIGN_RIGHT);
            addCell(table, formatMoney(line.getLineTotal()), Element.ALIGN_RIGHT);
        }

        if (purchase.getSubtotalExclTax() != null) {
            addSummaryRow(table, "Subtotal Excl Tax", formatMoney(purchase.getSubtotalExclTax()), 5);
        }
        if (purchase.getTotalGstAmount() != null) {
            addSummaryRow(table, "GST Amount", formatMoney(purchase.getTotalGstAmount()), 5);
        }
        addGrandTotalRow(table, "Total Payable", formatMoney(purchase.getTotalPayableAmount()), 5);
        document.add(table);

        addFooterNote(document, "Inward goods verified and received in inventory.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generatePurchaseReturnPdf(Long returnId) {
        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase return not found: " + returnId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "PURCHASE RETURN DEBIT NOTE", purchaseReturn.getReturnNumber(), purchaseReturn.getReturnDate());
        addSupplierPartySection(document, purchaseReturn.getSupplier(), purchaseReturn.getSupplier().getName(), purchaseReturn.getReturnDate(), null);

        Paragraph refPara = new Paragraph("Linked Purchase: " + purchaseReturn.getPurchase().getPurchaseNumber() +
                " | Reason: " + (purchaseReturn.getReason() != null ? purchaseReturn.getReason() : "None"), FONT_BODY_BOLD);
        refPara.setSpacingAfter(10);
        document.add(refPara);

        float[] widths = {1f, 5.5f, 2f, 1.5f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Returned Item");
        addHeaderCell(table, "Size");
        addHeaderCell(table, "Qty");
        addHeaderCell(table, "Unit Cost (₹)");
        addHeaderCell(table, "Total (₹)");

        int idx = 1;
        for (PurchaseReturnLine line : purchaseReturn.getLines()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, line.getPurchaseLine().getProductName(), Element.ALIGN_LEFT);
            addCell(table, line.getPurchaseLine().getSizeLabel(), Element.ALIGN_LEFT);
            addCell(table, String.valueOf(line.getReturnedQuantity()), Element.ALIGN_CENTER);
            addCell(table, formatMoney(line.getUnitCost()), Element.ALIGN_RIGHT);
            addCell(table, formatMoney(line.getTotalAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Debit Amount", formatMoney(purchaseReturn.getTotalReturnAmount()), 5);
        document.add(table);

        addFooterNote(document, "Debit note posted against supplier ledger.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateSupplierPaymentPdf(Long paymentId) {
        SupplierPayment payment = supplierPaymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier payment not found: " + paymentId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "SUPPLIER PAYMENT VOUCHER", payment.getPaymentNumber(), payment.getPaymentDate());
        addSupplierPartySection(document, payment.getSupplier(), payment.getSupplier().getName(), payment.getPaymentDate(), null);

        float[] widths = {1f, 3f, 4f, 4f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Payment Method");
        addHeaderCell(table, "Reference");
        addHeaderCell(table, "Amount (₹)");

        int idx = 1;
        for (PaymentComponent comp : payment.getComponents()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, comp.getMethod().name(), Element.ALIGN_LEFT);
            addCell(table, comp.getOnlineReference() != null ? comp.getOnlineReference() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(comp.getAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Payment", formatMoney(payment.getTotalAmount()), 3);
        addSummaryRow(table, "Allocated to Bills", formatMoney(payment.getTotalAmount().subtract(payment.getUnallocatedAmount())), 3);
        addSummaryRow(table, "Available Supplier Advance", formatMoney(payment.getUnallocatedAmount()), 3);
        document.add(table);

        addFooterNote(document, "Authorized signature payment voucher.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateSupplierRefundPdf(Long refundId) {
        SupplierRefund refund = supplierRefundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier refund not found: " + refundId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "SUPPLIER REFUND RECEIPT", refund.getRefundNumber(), refund.getRefundDate());
        addSupplierPartySection(document, refund.getSupplier(), refund.getSupplier().getName(), refund.getRefundDate(), null);

        Paragraph reasonPara = new Paragraph("Refund Reason: " + refund.getReason(), FONT_BODY_BOLD);
        reasonPara.setSpacingAfter(10);
        document.add(reasonPara);

        float[] widths = {1f, 3f, 4f, 4f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Payment Method");
        addHeaderCell(table, "Reference");
        addHeaderCell(table, "Refund Amount (₹)");

        int idx = 1;
        for (PaymentComponent comp : refund.getComponents()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, comp.getMethod().name(), Element.ALIGN_LEFT);
            addCell(table, comp.getOnlineReference() != null ? comp.getOnlineReference() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(comp.getAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Refund Received", formatMoney(refund.getTotalAmount()), 3);
        document.add(table);

        addFooterNote(document, "Supplier refund credited to bank/cash.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateCustomerLedgerPdf(Long customerId, LocalDate startDate, LocalDate endDate) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        CustomerLedgerStatementDto statement = customerLedgerService.getLedgerStatement(customerId, startDate, endDate, Pageable.unpaged());
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "CUSTOMER STATEMENT OF ACCOUNT", customer.getCustomerCode(), LocalDate.now());
        addCustomerPartySection(document, customer, customer.getName(), statement.getStartDate(), statement.getEndDate());

        Paragraph periodPara = new Paragraph(String.format("Statement Period: %s to %s",
                statement.getStartDate().format(DATE_FMT), statement.getEndDate().format(DATE_FMT)), FONT_BODY_BOLD);
        periodPara.setSpacingAfter(10);
        document.add(periodPara);

        float[] widths = {2f, 3f, 4f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "Date");
        addHeaderCell(table, "Type");
        addHeaderCell(table, "Notes");
        addHeaderCell(table, "Amount (₹)");
        addHeaderCell(table, "Balance (₹)");

        addSummaryRow(table, "Opening Balance", formatMoney(statement.getOpeningBalance()), 4);

        if (statement.getEntries() != null && statement.getEntries().getData() != null) {
            for (var entry : statement.getEntries().getData()) {
                addCell(table, entry.getEffectiveDate().format(DATE_FMT), Element.ALIGN_CENTER);
                addCell(table, entry.getSourceType().name(), Element.ALIGN_LEFT);
                addCell(table, entry.getNotes() != null ? entry.getNotes() : "-", Element.ALIGN_LEFT);
                addCell(table, formatMoney(entry.getAmount()), Element.ALIGN_RIGHT);
                addCell(table, formatMoney(entry.getRunningBalance()), Element.ALIGN_RIGHT);
            }
        }

        addGrandTotalRow(table, "Closing Balance", formatMoney(statement.getClosingBalance()), 4);
        document.add(table);

        addFooterNote(document, "Please reconcile this statement and report any discrepancies promptly.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateSupplierLedgerPdf(Long supplierId, LocalDate startDate, LocalDate endDate) {
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + supplierId));
        SupplierLedgerStatementDto statement = supplierLedgerService.getLedgerStatement(supplierId, startDate, endDate, Pageable.unpaged());
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "SUPPLIER STATEMENT OF ACCOUNT", supplier.getSupplierCode(), LocalDate.now());
        addSupplierPartySection(document, supplier, supplier.getName(), statement.getStartDate(), null);

        Paragraph periodPara = new Paragraph(String.format("Statement Period: %s to %s",
                statement.getStartDate().format(DATE_FMT), statement.getEndDate().format(DATE_FMT)), FONT_BODY_BOLD);
        periodPara.setSpacingAfter(10);
        document.add(periodPara);

        float[] widths = {2f, 3f, 4f, 2.5f, 2.5f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "Date");
        addHeaderCell(table, "Type");
        addHeaderCell(table, "Notes");
        addHeaderCell(table, "Amount (₹)");
        addHeaderCell(table, "Balance (₹)");

        addSummaryRow(table, "Opening Balance", formatMoney(statement.getOpeningBalance()), 4);

        if (statement.getEntries() != null && statement.getEntries().getData() != null) {
            for (var entry : statement.getEntries().getData()) {
                addCell(table, entry.getEffectiveDate().format(DATE_FMT), Element.ALIGN_CENTER);
                addCell(table, entry.getSourceType().name(), Element.ALIGN_LEFT);
                addCell(table, entry.getNotes() != null ? entry.getNotes() : "-", Element.ALIGN_LEFT);
                addCell(table, formatMoney(entry.getAmount()), Element.ALIGN_RIGHT);
                addCell(table, formatMoney(entry.getRunningBalance()), Element.ALIGN_RIGHT);
            }
        }

        addGrandTotalRow(table, "Closing Balance", formatMoney(statement.getClosingBalance()), 4);
        document.add(table);

        addFooterNote(document, "Official supplier statement of account.");
        document.close();
        return out.toByteArray();
    }

    @Transactional(readOnly = true)
    public byte[] generateExpensePdf(Long expenseId) {
        OperationalExpense expense = operationalExpenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + expenseId));
        ShopSettings settings = getShopSettings();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        addHeaderSection(document, settings, "OPERATIONAL EXPENSE VOUCHER", expense.getExpenseNumber(), expense.getExpenseDate());

        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(12);

        meta.addCell(createCleanCell("Category: " + expense.getCategory(), Element.ALIGN_LEFT, FONT_BODY_BOLD));
        meta.addCell(createCleanCell("Status: " + expense.getStatus(), Element.ALIGN_RIGHT, FONT_BODY_BOLD));
        meta.addCell(createCleanCell("Description: " + (expense.getDescription() != null && !expense.getDescription().isBlank() ? expense.getDescription() : "-"), Element.ALIGN_LEFT, FONT_BODY));
        meta.addCell(createCleanCell("Ext Ref: " + (expense.getExternalReference() != null ? expense.getExternalReference() : "-"), Element.ALIGN_RIGHT, FONT_BODY));
        document.add(meta);

        float[] widths = {1f, 4f, 4f, 3f};
        PdfPTable table = createTable(widths);
        addHeaderCell(table, "#");
        addHeaderCell(table, "Payment Method");
        addHeaderCell(table, "Reference");
        addHeaderCell(table, "Amount (₹)");

        int idx = 1;
        for (OperationalExpenseComponent comp : expense.getComponents()) {
            addCell(table, String.valueOf(idx++), Element.ALIGN_CENTER);
            addCell(table, comp.getMethod().name(), Element.ALIGN_LEFT);
            addCell(table, comp.getOnlineReference() != null ? comp.getOnlineReference() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(comp.getAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Expense Paid", formatMoney(expense.getAmount()), 3);
        document.add(table);

        if (expense.getNotes() != null && !expense.getNotes().isBlank()) {
            Paragraph notes = new Paragraph("Notes: " + expense.getNotes(), FONT_MUTED);
            notes.setSpacingBefore(8);
            document.add(notes);
        }

        addFooterNote(document, "Shop operational expense payment voucher.");
        document.close();
        return out.toByteArray();
    }

    private ShopSettings getShopSettings() {
        return shopSettingsRepository.findById(ShopSettings.SINGLETON_ID).orElse(null);
    }

    private void addHeaderSection(Document document, ShopSettings settings, String title, String docNumber, LocalDate docDate) {
        addHeaderSection(document, settings, title, "Doc #: ", docNumber, docDate);
    }

    private void addHeaderSection(Document document, ShopSettings settings, String title, String docNumberLabel, String docNumber, LocalDate docDate) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(12);

        String shopName = settings != null && settings.getName() != null ? settings.getName() : "Himmat Enterprises";
        String shopAddress = settings != null && settings.getAddress() != null ? settings.getAddress() : "";
        String shopPhone = settings != null && settings.getPhone() != null ? "Phone: " + settings.getPhone() : "";
        String shopEmail = settings != null && settings.getEmail() != null && !settings.getEmail().isBlank() ? "Email: " + settings.getEmail() : "";
        String shopGstin = settings != null && settings.getGstin() != null ? "GSTIN/UIN: " + settings.getGstin() : "";
        String shopState = settings != null && settings.getStateCode() != null && !settings.getStateCode().isBlank() ? "State Code: " + settings.getStateCode() : "";

        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(PdfPCell.NO_BORDER);
        leftCell.addElement(new Paragraph(shopName, FONT_SHOP_NAME));
        if (!shopAddress.isBlank()) leftCell.addElement(new Paragraph(shopAddress, FONT_MUTED));
        if (!shopPhone.isBlank()) leftCell.addElement(new Paragraph(shopPhone, FONT_MUTED));
        if (!shopEmail.isBlank()) leftCell.addElement(new Paragraph(shopEmail, FONT_MUTED));
        if (!shopGstin.isBlank()) leftCell.addElement(new Paragraph(shopGstin + (shopState.isBlank() ? "" : "   |   " + shopState), FONT_MUTED));
        table.addCell(leftCell);

        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(PdfPCell.NO_BORDER);
        rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph titlePara = new Paragraph(title, FONT_DOC_TITLE);
        titlePara.setAlignment(Element.ALIGN_RIGHT);
        rightCell.addElement(titlePara);

        Paragraph numPara = new Paragraph(docNumberLabel + docNumber, FONT_BODY_BOLD);
        numPara.setAlignment(Element.ALIGN_RIGHT);
        rightCell.addElement(numPara);

        if (docDate != null) {
            Paragraph datePara = new Paragraph("Date: " + docDate.format(DATE_FMT), FONT_BODY);
            datePara.setAlignment(Element.ALIGN_RIGHT);
            rightCell.addElement(datePara);
        }
        table.addCell(rightCell);

        document.add(table);
    }

    private void addCustomerPartySection(Document document, Customer customer, String customerName, LocalDate invoiceDate, LocalDate dueDate) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(14);

        PdfPCell left = new PdfPCell();
        left.setBorder(PdfPCell.NO_BORDER);
        left.addElement(new Paragraph("BILL TO:", FONT_HEADER));
        left.addElement(new Paragraph(customerName != null ? customerName : (customer != null ? customer.getName() : "-"), FONT_BODY_BOLD));
        if (customer != null) {
            if (customer.getPhone() != null && !customer.getPhone().isBlank()) {
                left.addElement(new Paragraph("Phone: " + customer.getPhone(), FONT_BODY));
            }
            if (customer.getGstin() != null && !customer.getGstin().isBlank()) {
                left.addElement(new Paragraph("GSTIN: " + customer.getGstin(), FONT_BODY));
            }
        }
        table.addCell(left);

        PdfPCell right = new PdfPCell();
        right.setBorder(PdfPCell.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (dueDate != null) {
            Paragraph duePara = new Paragraph("Due Date: " + dueDate.format(DATE_FMT), FONT_BODY_BOLD);
            duePara.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(duePara);
        }
        table.addCell(right);

        document.add(table);
    }

    private void addInvoicePartySection(Document document, SalesInvoice invoice) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(14);

        Customer customer = invoice.getCustomer();
        PdfPCell left = new PdfPCell();
        left.setBorder(PdfPCell.NO_BORDER);
        left.addElement(new Paragraph("BILL TO:", FONT_HEADER));
        left.addElement(new Paragraph(invoice.getCustomerName() != null ? invoice.getCustomerName() : (customer != null ? customer.getName() : "-"), FONT_BODY_BOLD));
        if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().isBlank()) {
            left.addElement(new Paragraph("Phone: " + invoice.getCustomerPhone(), FONT_BODY));
        } else if (customer != null && customer.getPhone() != null && !customer.getPhone().isBlank()) {
            left.addElement(new Paragraph("Phone: " + customer.getPhone(), FONT_BODY));
        }
        String gstin = invoice.getCustomerGstin() != null && !invoice.getCustomerGstin().isBlank()
                ? invoice.getCustomerGstin()
                : (customer != null ? customer.getGstin() : null);
        if (gstin != null && !gstin.isBlank()) {
            left.addElement(new Paragraph("GSTIN: " + gstin, FONT_BODY));
        }
        if (invoice.getSiteName() != null && !invoice.getSiteName().isBlank()) {
            left.addElement(new Paragraph("Delivery Site: " + invoice.getSiteName(), FONT_BODY));
        }
        table.addCell(left);

        PdfPCell right = new PdfPCell();
        right.setBorder(PdfPCell.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (invoice.getStatus() == InvoiceStatus.QUOTATION) {
            Paragraph qStatus = new Paragraph(
                    "Status: QUOTATION (Estimate)",
                    new Font(Font.HELVETICA, 9, Font.BOLD, new Color(15, 118, 110))
            );
            qStatus.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(qStatus);
            Paragraph qNote = new Paragraph("No stock or payment posted yet", FONT_MUTED);
            qNote.setAlignment(Element.ALIGN_RIGHT);
            qNote.setSpacingBefore(2);
            right.addElement(qNote);
        } else {
            if (invoice.getDueDate() != null) {
                Paragraph duePara = new Paragraph("Due Date: " + invoice.getDueDate().format(DATE_FMT), FONT_BODY_BOLD);
                duePara.setAlignment(Element.ALIGN_RIGHT);
                right.addElement(duePara);
            }

            SettlementStatus status = invoice.getSettlementStatus() != null ? invoice.getSettlementStatus() : SettlementStatus.UNPAID;
            Color statusColor = switch (status) {
                case PAID -> new Color(0, 120, 70);
                case PARTIALLY_PAID -> new Color(180, 100, 0);
                case UNPAID -> new Color(180, 30, 30);
            };
            Paragraph statusPara = new Paragraph(
                    "Payment Status: " + formatSettlementStatus(status),
                    new Font(Font.HELVETICA, 9, Font.BOLD, statusColor)
            );
            statusPara.setAlignment(Element.ALIGN_RIGHT);
            statusPara.setSpacingBefore(3);
            right.addElement(statusPara);

            BigDecimal outstanding = invoice.getOutstandingAmount();
            Paragraph outPara = new Paragraph(
                    "Balance Due: Rs. " + formatMoney(outstanding),
                    outstanding.compareTo(BigDecimal.ZERO) > 0 ? FONT_BODY_BOLD : FONT_MUTED
            );
            outPara.setAlignment(Element.ALIGN_RIGHT);
            outPara.setSpacingBefore(2);
            right.addElement(outPara);
        }

        table.addCell(right);
        document.add(table);
    }

    private void addGstInvoicePartySection(Document document, SalesInvoice invoice) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(12);

        Customer customer = invoice.getCustomer();
        String buyerName = invoice.getCustomerName() != null ? invoice.getCustomerName() : (customer != null ? customer.getName() : "-");
        String buyerPhone = invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().isBlank()
                ? invoice.getCustomerPhone()
                : (customer != null ? customer.getPhone() : null);
        String buyerGstin = invoice.getCustomerGstin() != null && !invoice.getCustomerGstin().isBlank()
                ? invoice.getCustomerGstin()
                : (customer != null ? customer.getGstin() : null);
        String buyerAddr = invoice.getCustomerAddress();

        PdfPCell billTo = new PdfPCell();
        billTo.setPadding(6);
        billTo.setBorderColor(Color.LIGHT_GRAY);
        billTo.addElement(new Paragraph("Buyer (Bill to)", FONT_HEADER));
        billTo.addElement(new Paragraph(buyerName, FONT_BODY_BOLD));
        if (buyerAddr != null && !buyerAddr.isBlank()) {
            billTo.addElement(new Paragraph(buyerAddr, FONT_BODY));
        }
        if (buyerPhone != null && !buyerPhone.isBlank()) {
            billTo.addElement(new Paragraph("Phone: " + buyerPhone, FONT_BODY));
        }
        if (buyerGstin != null && !buyerGstin.isBlank()) {
            billTo.addElement(new Paragraph("GSTIN/UIN: " + buyerGstin, FONT_BODY));
        }
        table.addCell(billTo);

        PdfPCell shipTo = new PdfPCell();
        shipTo.setPadding(6);
        shipTo.setBorderColor(Color.LIGHT_GRAY);
        shipTo.addElement(new Paragraph("Consignee (Ship to)", FONT_HEADER));
        if (invoice.getSiteName() != null && !invoice.getSiteName().isBlank()) {
            shipTo.addElement(new Paragraph(buyerName + " - " + invoice.getSiteName(), FONT_BODY_BOLD));
            if (invoice.getSiteAddress() != null && !invoice.getSiteAddress().isBlank()) {
                shipTo.addElement(new Paragraph(invoice.getSiteAddress(), FONT_BODY));
            }
        } else {
            shipTo.addElement(new Paragraph(buyerName, FONT_BODY_BOLD));
            if (buyerAddr != null && !buyerAddr.isBlank()) {
                shipTo.addElement(new Paragraph(buyerAddr, FONT_BODY));
            }
        }
        if (buyerGstin != null && !buyerGstin.isBlank()) {
            shipTo.addElement(new Paragraph("GSTIN/UIN: " + buyerGstin, FONT_BODY));
        }
        if (invoice.getStatus() == InvoiceStatus.QUOTATION) {
            Paragraph qPara = new Paragraph("Status: QUOTATION (Estimate)", FONT_MUTED);
            shipTo.addElement(qPara);
        } else if (invoice.getDueDate() != null) {
            shipTo.addElement(new Paragraph("Due Date: " + invoice.getDueDate().format(DATE_FMT), FONT_MUTED));
        }
        table.addCell(shipTo);

        document.add(table);
    }

    private void addInvoiceSettlementSummary(Document document, SalesInvoice invoice) {
        Paragraph heading = new Paragraph("PAYMENT STATUS & SETTLEMENT SUMMARY", FONT_HEADER);
        heading.setSpacingBefore(4);
        heading.setSpacingAfter(4);
        document.add(heading);

        float[] widths = {6.5f, 3.5f};
        PdfPTable table = createTable(widths);
        table.setSpacingBefore(2);
        table.setSpacingAfter(12);
        table.setKeepTogether(true);

        SettlementStatus status = invoice.getSettlementStatus() != null ? invoice.getSettlementStatus() : SettlementStatus.UNPAID;
        BigDecimal totalReturned = invoice.getTotalReturnedAmount() != null ? invoice.getTotalReturnedAmount() : BigDecimal.ZERO;
        BigDecimal effectivePayable = invoice.getEffectivePayableAmount();
        BigDecimal totalPaid = invoice.getTotalAllocatedAmount() != null ? invoice.getTotalAllocatedAmount() : BigDecimal.ZERO;
        BigDecimal outstanding = invoice.getOutstandingAmount();

        addCell(table, "Payment Status", Element.ALIGN_LEFT);
        addCell(table, formatSettlementStatus(status), Element.ALIGN_RIGHT);

        addCell(table, "Invoice Total (Rs.)", Element.ALIGN_LEFT);
        addCell(table, formatMoney(invoice.getTotalPayableAmount()), Element.ALIGN_RIGHT);

        if (totalReturned.compareTo(BigDecimal.ZERO) > 0) {
            addCell(table, "Less: Returns / Credit Applied (Rs.)", Element.ALIGN_LEFT);
            addCell(table, "-" + formatMoney(totalReturned), Element.ALIGN_RIGHT);

            addCell(table, "Effective Payable Amount (Rs.)", Element.ALIGN_LEFT);
            addCell(table, formatMoney(effectivePayable), Element.ALIGN_RIGHT);
        }

        addCell(table, "Total Paid / Credit Allocated (Rs.)", Element.ALIGN_LEFT);
        addCell(table, formatMoney(totalPaid), Element.ALIGN_RIGHT);

        addGrandTotalRow(table, "Outstanding Balance Due (Rs.)", formatMoney(outstanding), 1);
        document.add(table);
    }

    private void addInvoicePaymentHistory(Document document, SalesInvoice invoice, List<ReceiptAllocation> allocations) {
        Paragraph heading = new Paragraph("PAYMENT HISTORY", FONT_HEADER);
        heading.setSpacingBefore(2);
        heading.setSpacingAfter(4);
        document.add(heading);

        if (allocations.isEmpty()) {
            Paragraph empty = new Paragraph(
                    "No payments or advance credit allocations recorded on this invoice yet.",
                    FONT_MUTED
            );
            empty.setSpacingAfter(10);
            document.add(empty);
            return;
        }

        float[] widths = {2.1f, 2.3f, 2.7f, 4.1f, 2.3f};
        PdfPTable table = createTable(widths);
        table.setHeaderRows(1);
        table.setSpacingBefore(2);
        table.setSpacingAfter(12);

        addHeaderCell(table, "Receipt #");
        addHeaderCell(table, "Date");
        addHeaderCell(table, "Source");
        addHeaderCell(table, "Payment Mode (Cash / Online)");
        addHeaderCell(table, "Amount (Rs.)");

        for (ReceiptAllocation alloc : allocations) {
            CustomerReceipt receipt = alloc.getCustomerReceipt();
            LocalDate receiptDate = receipt.getReceiptDate();
            LocalDate allocDate = alloc.getCreatedAt() != null
                    ? LocalDate.ofInstant(alloc.getCreatedAt(), BusinessClock.BUSINESS_ZONE)
                    : receiptDate;

            boolean isAdvanceCredit = alloc.getBusinessEvent() != null
                    && receipt.getBusinessEvent() != null
                    && !receipt.getBusinessEvent().getId().equals(alloc.getBusinessEvent().getId());

            String dateText = receiptDate.format(DATE_FMT);
            if (isAdvanceCredit && !allocDate.equals(receiptDate)) {
                dateText = allocDate.format(DATE_FMT) + " (Rec: " + receiptDate.format(DATE_FMT) + ")";
            }

            String sourceText = isAdvanceCredit ? "Advance Credit Applied" : "Direct Payment";
            if (receipt.getNotes() != null && !receipt.getNotes().isBlank()) {
                sourceText = sourceText + " - " + receipt.getNotes().trim();
            }

            addCell(table, receipt.getReceiptNumber(), Element.ALIGN_LEFT);
            addCell(table, dateText, Element.ALIGN_CENTER);
            addCell(table, sourceText, Element.ALIGN_LEFT);
            addCell(table, formatReceiptModes(receipt), Element.ALIGN_LEFT);
            addCell(table, formatMoney(alloc.getAllocatedAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Paid / Credit Applied (Rs.)", formatMoney(invoice.getTotalAllocatedAmount()), 4);
        document.add(table);
    }

    private void addInvoiceReturnHistory(Document document, SalesInvoice invoice, List<CustomerReturn> returns) {
        Paragraph heading = new Paragraph("RETURNS & CREDIT NOTES APPLIED", FONT_HEADER);
        heading.setSpacingBefore(2);
        heading.setSpacingAfter(4);
        document.add(heading);

        float[] widths = {2.2f, 2.2f, 6.8f, 2.3f};
        PdfPTable table = createTable(widths);
        table.setHeaderRows(1);
        table.setSpacingBefore(2);
        table.setSpacingAfter(12);

        addHeaderCell(table, "Return #");
        addHeaderCell(table, "Date");
        addHeaderCell(table, "Reason");
        addHeaderCell(table, "Credit (Rs.)");

        for (CustomerReturn ret : returns) {
            addCell(table, ret.getReturnNumber(), Element.ALIGN_LEFT);
            addCell(table, ret.getReturnDate().format(DATE_FMT), Element.ALIGN_CENTER);
            addCell(table, ret.getReason() != null && !ret.getReason().isBlank() ? ret.getReason() : "-", Element.ALIGN_LEFT);
            addCell(table, formatMoney(ret.getTotalReturnAmount()), Element.ALIGN_RIGHT);
        }

        addGrandTotalRow(table, "Total Return Credit Applied (Rs.)", formatMoney(invoice.getTotalReturnedAmount()), 3);
        document.add(table);
    }

    private String formatSettlementStatus(SettlementStatus status) {
        if (status == null) return "UNPAID";
        return switch (status) {
            case PAID -> "PAID";
            case PARTIALLY_PAID -> "PARTIALLY PAID";
            case UNPAID -> "UNPAID";
        };
    }

    private String formatReceiptModes(CustomerReceipt receipt) {
        List<CustomerReceiptComponent> comps = receipt.getComponents();
        if (comps == null || comps.isEmpty()) {
            return "-";
        }
        boolean showSplitAmounts = comps.size() > 1;
        return comps.stream().map(comp -> {
            String base = comp.getMethod() == PaymentMethod.ONLINE ? "Online" : "Cash";
            if (comp.getMethod() == PaymentMethod.ONLINE && comp.getOnlineReference() != null && !comp.getOnlineReference().isBlank()) {
                base += " (Ref: " + comp.getOnlineReference().trim() + ")";
            }
            if (showSplitAmounts) {
                base += " [Rs. " + formatMoney(comp.getAmount()) + "]";
            }
            return base;
        }).collect(Collectors.joining(", "));
    }

    private void addSupplierPartySection(Document document, Supplier supplier, String supplierName, LocalDate date, String supplierInvNum) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingAfter(14);

        PdfPCell left = new PdfPCell();
        left.setBorder(PdfPCell.NO_BORDER);
        left.addElement(new Paragraph("SUPPLIER / VENDOR:", FONT_HEADER));
        left.addElement(new Paragraph(supplierName != null ? supplierName : (supplier != null ? supplier.getName() : "-"), FONT_BODY_BOLD));
        if (supplier != null) {
            if (supplier.getPhone() != null && !supplier.getPhone().isBlank()) {
                left.addElement(new Paragraph("Phone: " + supplier.getPhone(), FONT_BODY));
            }
            if (supplier.getGstin() != null && !supplier.getGstin().isBlank()) {
                left.addElement(new Paragraph("GSTIN: " + supplier.getGstin(), FONT_BODY));
            }
        }
        table.addCell(left);

        PdfPCell right = new PdfPCell();
        right.setBorder(PdfPCell.NO_BORDER);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (supplierInvNum != null && !supplierInvNum.isBlank()) {
            Paragraph invPara = new Paragraph("Supplier Bill #: " + supplierInvNum, FONT_BODY_BOLD);
            invPara.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(invPara);
        }
        table.addCell(right);

        document.add(table);
    }

    private PdfPTable createTable(float[] widths) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        table.setSpacingAfter(14);
        return table;
    }

    private void addHeaderCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, FONT_HEADER));
        cell.setBackgroundColor(HEADER_BG);
        cell.setPadding(5);
        cell.setBorderColor(Color.LIGHT_GRAY);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addCell(PdfPTable table, String text, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", FONT_BODY));
        cell.setPadding(5);
        cell.setBorderColor(Color.LIGHT_GRAY);
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    private void addSummaryRow(PdfPTable table, String label, String value, int labelColspan) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, FONT_BODY_BOLD));
        labelCell.setColspan(labelColspan);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setPadding(5);
        labelCell.setBorderColor(Color.LIGHT_GRAY);
        table.addCell(labelCell);

        PdfPCell valCell = new PdfPCell(new Phrase(value, FONT_BODY_BOLD));
        valCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valCell.setPadding(5);
        valCell.setBorderColor(Color.LIGHT_GRAY);
        table.addCell(valCell);
    }

    private void addGrandTotalRow(PdfPTable table, String label, String value, int labelColspan) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, FONT_HEADER));
        labelCell.setColspan(labelColspan);
        labelCell.setBackgroundColor(HEADER_BG);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setPadding(6);
        labelCell.setBorderColor(Color.LIGHT_GRAY);
        table.addCell(labelCell);

        PdfPCell valCell = new PdfPCell(new Phrase(value, FONT_HEADER));
        valCell.setBackgroundColor(HEADER_BG);
        valCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valCell.setPadding(6);
        valCell.setBorderColor(Color.LIGHT_GRAY);
        table.addCell(valCell);
    }

    private PdfPCell createCleanCell(String text, int alignment, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setHorizontalAlignment(alignment);
        cell.setPadding(3);
        return cell;
    }

    private void addFooterNote(Document document, String note) {
        Paragraph p = new Paragraph(note, FONT_MUTED);
        p.setSpacingBefore(12);
        p.setAlignment(Element.ALIGN_CENTER);
        document.add(p);
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) return "0.00";
        return amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Stamps multi-page continuation notice ("Continue to page number X") at the bottom of intermediate pages
     * and page numbers ("Page X of Y") across multi-page invoice / quotation PDFs.
     */
    private static final class ContinuationFooterPageEvent extends PdfPageEventHelper {
        private record PageTemplateEntry(int pageNumber, PdfTemplate continuationTemplate, PdfTemplate pageInfoTemplate) {}

        private final List<PageTemplateEntry> entries = new ArrayList<>();
        private final BaseFont baseFont;
        private int lastPageNumber = 0;

        ContinuationFooterPageEvent() {
            try {
                this.baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to initialize PDF base font", e);
            }
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            int currentPage = writer.getPageNumber();
            lastPageNumber = Math.max(lastPageNumber, currentPage);

            PdfContentByte cb = writer.getDirectContent();
            PdfTemplate pageInfoTemplate = cb.createTemplate(120, 16);
            PdfTemplate continuationTemplate = cb.createTemplate(240, 16);

            float leftX = document.left();
            float rightX = document.right();
            float footerY = document.bottom() - 24;

            cb.addTemplate(pageInfoTemplate, leftX, footerY);
            cb.addTemplate(continuationTemplate, rightX - 240, footerY);

            entries.add(new PageTemplateEntry(currentPage, continuationTemplate, pageInfoTemplate));
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            int totalPages = Math.max(lastPageNumber, 1);
            if (totalPages <= 1) {
                return;
            }
            for (PageTemplateEntry entry : entries) {
                entry.pageInfoTemplate().beginText();
                entry.pageInfoTemplate().setFontAndSize(baseFont, 8);
                entry.pageInfoTemplate().setColorFill(Color.GRAY);
                entry.pageInfoTemplate().showText("Page " + entry.pageNumber() + " of " + totalPages);
                entry.pageInfoTemplate().endText();

                if (entry.pageNumber() < totalPages) {
                    String contText = "Continue to page number " + (entry.pageNumber() + 1);
                    entry.continuationTemplate().beginText();
                    entry.continuationTemplate().setFontAndSize(baseFont, 8.5f);
                    entry.continuationTemplate().setColorFill(Color.DARK_GRAY);
                    entry.continuationTemplate().showTextAligned(
                            Element.ALIGN_RIGHT,
                            contText,
                            240,
                            0,
                            0
                    );
                    entry.continuationTemplate().endText();
                }
            }
        }
    }
}
