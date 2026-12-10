-- Migration: V10__invoice_extra_discount.sql
-- Description: Optional bill-level extra discount on sales invoices

ALTER TABLE sales_invoice
    ADD COLUMN IF NOT EXISTS extra_discount_amount NUMERIC(18, 2) NOT NULL DEFAULT 0.00;
