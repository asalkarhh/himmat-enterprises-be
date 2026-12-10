-- Migration: V11__quotation_status_support.sql
-- Description: Allow QUOTATION status in sales_invoice for customer quotations prior to stock/ledger posting

ALTER TABLE sales_invoice DROP CONSTRAINT IF EXISTS chk_sales_invoice_status;
ALTER TABLE sales_invoice ADD CONSTRAINT chk_sales_invoice_status CHECK (status IN ('QUOTATION', 'POSTED', 'CANCELLED'));
