-- P01-007.1 / DEC-0022 option B: reconcile V1-era core tables with the current entity model.
-- 1. Unambiguous renames keep existing data (legacy column -> entity column).
-- 2. Entity columns with no legacy source are added; entity defaults fill existing rows.
-- 3. Legacy columns the entities no longer write lose NOT NULL (kept, not dropped: no data is destroyed).
-- 4. Entity NOT NULL is enforced at the end on every column that has no NULLs left
--    (always true on a fresh install; legacy rows without a derivable value stay nullable, with a NOTICE).

-- 1. Renames ---------------------------------------------------------------------------------------
ALTER TABLE sale RENAME COLUMN discount TO order_discount;
ALTER TABLE sale ALTER COLUMN order_discount TYPE numeric(15,2);
ALTER TABLE sale RENAME COLUMN order_tax TO total_tax_amount;
ALTER TABLE sale ALTER COLUMN total_tax_amount TYPE numeric(15,2);

ALTER TABLE purchase RENAME COLUMN discount TO order_discount;

ALTER TABLE sale_return RENAME COLUMN sale_id TO original_sale_id;
ALTER TABLE sale_return RENAME COLUMN return_status TO sale_status;
ALTER TABLE sale_return RENAME COLUMN return_discount TO order_discount;
ALTER TABLE sale_return RENAME COLUMN return_tax TO order_tax;
ALTER TABLE sale_return RENAME COLUMN refund_amount_txn_currency TO total_amount_txn_currency;
ALTER TABLE sale_return RENAME COLUMN refund_amount_base_currency TO total_amount_base_currency;

ALTER TABLE purchase_return RENAME COLUMN return_status TO purchase_status;
ALTER TABLE purchase_return RENAME COLUMN shipment_status TO shipping_status;
ALTER TABLE purchase_return RENAME COLUMN return_discount TO order_discount;
ALTER TABLE purchase_return RENAME COLUMN return_tax TO order_tax;
ALTER TABLE purchase_return RENAME COLUMN refund_amount_txn_currency TO total_amount_txn_currency;
ALTER TABLE purchase_return RENAME COLUMN refund_amount_base_currency TO total_amount_base_currency;

ALTER TABLE sale_product RENAME COLUMN sale_qty TO quantity;

ALTER TABLE purchase_product RENAME COLUMN purchase_qty TO quantity;
ALTER TABLE purchase_product RENAME COLUMN product_discount TO discount;
ALTER TABLE purchase_product RENAME COLUMN product_tax TO tax_amount;
ALTER TABLE purchase_product ALTER COLUMN discount TYPE numeric(15,2), ALTER COLUMN tax_amount TYPE numeric(15,2),
 ALTER COLUMN sub_total TYPE numeric(15,2);
UPDATE purchase_product SET discount = coalesce(discount, 0), tax_amount = coalesce(tax_amount, 0)
 WHERE discount IS NULL OR tax_amount IS NULL;

ALTER TABLE purchase_return_product RENAME COLUMN return_qty TO quantity;
ALTER TABLE purchase_return_product RENAME COLUMN product_discount TO discount;
ALTER TABLE purchase_return_product RENAME COLUMN product_tax TO tax_amount;
ALTER TABLE purchase_return_product ALTER COLUMN discount TYPE numeric(15,2), ALTER COLUMN tax_amount TYPE numeric(15,2);

ALTER TABLE sale_return_product RENAME COLUMN return_qty TO quantity;
ALTER TABLE sale_return_product RENAME COLUMN return_discount TO discount;
ALTER TABLE sale_return_product RENAME COLUMN return_tax TO tax_amount;
ALTER TABLE sale_return_product ALTER COLUMN discount TYPE numeric(15,2), ALTER COLUMN tax_amount TYPE numeric(15,2);
UPDATE sale_return_product SET discount = coalesce(discount, 0), tax_amount = coalesce(tax_amount, 0)
 WHERE discount IS NULL OR tax_amount IS NULL;

ALTER TABLE tax_settings RENAME COLUMN tax_type TO tax_category;
ALTER TABLE tax_settings RENAME COLUMN inclusive_type TO inclusion_type;
ALTER TABLE tax_settings RENAME COLUMN calculation_type TO application_order;

ALTER TABLE product_taxes RENAME COLUMN tax_type TO tax_category;

ALTER TABLE payment_transaction_logs RENAME COLUMN "timestamp" TO created_at;

-- User profile fields moved to user_profiles (V7); copy them for existing users.
INSERT INTO user_profiles (user_id, firstname, lastname, gender, date_of_birth, language, timezone, department,
 position_title, address_line1, address_line2, city, state, country, postal_code, profile_image_url)
SELECT id, firstname, lastname, gender, date_of_birth, language, timezone, department,
 position_title, address_line1, address_line2, city, state, country, postal_code, profile_image_url
FROM users
ON CONFLICT (user_id) DO NOTHING;

-- 2. Entity columns without a legacy source ---------------------------------------------------------
ALTER TABLE companies ADD COLUMN exchange_rate_mode varchar(255) NOT NULL DEFAULT 'SYSTEM'
 CHECK (exchange_rate_mode IN ('SYSTEM','MANUAL'));
ALTER TABLE customers ADD COLUMN customer_group varchar(255) NOT NULL DEFAULT 'RETAIL'
 CHECK (customer_group IN ('RETAIL','WHOLESALE','VIP','EMPLOYEE','DISTRIBUTOR','GOVERNMENT','NON_PROFIT'));

ALTER TABLE smtp_settings
 ADD COLUMN connection_timeout integer NOT NULL DEFAULT 5000,
 ADD COLUMN timeout integer NOT NULL DEFAULT 5000,
 ADD COLUMN write_timeout integer NOT NULL DEFAULT 5000,
 ADD COLUMN is_active boolean NOT NULL DEFAULT true,
 ADD COLUMN created_at timestamp(6),
 ADD COLUMN updated_at timestamp(6);

ALTER TABLE payment_transaction_logs
 ADD COLUMN status varchar(30) CHECK (status IN ('PENDING','AUTHORIZED','CAPTURED','PAID','PARTIALLY_PAID','UNPAID',
  'FAILED','CANCELLED','REFUNDED','PARTIALLY_REFUNDED')),
 ADD COLUMN attempt_number integer,
 ADD COLUMN latency_ms bigint;

ALTER TABLE payments
 ADD COLUMN warehouse_id bigint REFERENCES warehouses(id),
 ADD COLUMN pos_terminal_id varchar(100),
 ADD COLUMN reference_amount numeric(18,4),
 ADD COLUMN reference_currency_code varchar(10),
 ADD COLUMN exchange_rate_source varchar(50) CHECK (exchange_rate_source IN ('API','MANUAL','COMPANY'));

ALTER TABLE product_taxes
 ADD COLUMN override_inclusion_type varchar(50) CHECK (override_inclusion_type IN ('INCLUSIVE','EXCLUSIVE')),
 ADD COLUMN override_application_order varchar(50) CHECK (override_application_order IN ('BEFORE_DISCOUNT','AFTER_DISCOUNT'));

ALTER TABLE sale
 ADD COLUMN subtotal_amount_txn_currency numeric(15,2),
 ADD COLUMN subtotal_amount_base_currency numeric(15,2),
 ADD COLUMN grand_total_txn_currency numeric(15,2),
 ADD COLUMN grand_total_base_currency numeric(15,2),
 ADD COLUMN paid_amount_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_base_currency numeric(15,2),
 ADD COLUMN rounding_amount numeric(15,2),
 ADD COLUMN total_discount_amount numeric(15,2),
 ADD COLUMN order_discount_value numeric(15,2),
 ADD COLUMN order_discount_type varchar(20) CHECK (order_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN payment_status varchar(30) CHECK (payment_status IN ('PENDING','AUTHORIZED','CAPTURED','PAID','PARTIALLY_PAID',
  'UNPAID','FAILED','CANCELLED','REFUNDED','PARTIALLY_REFUNDED')),
 ADD COLUMN due_date date,
 ADD COLUMN applied_discount_id bigint REFERENCES discounts(id),
 ADD COLUMN discount_code varchar(100),
 ADD COLUMN discount_name varchar(255),
 ADD COLUMN discount_description text,
 ADD COLUMN discount_source varchar(30) CHECK (discount_source IN ('MANUAL','AUTOMATIC','STAFF','WHOLESALE','LOYALTY','SYSTEM')),
 ADD COLUMN applied_promotion_id bigint REFERENCES promotions(id),
 ADD COLUMN promotion_code varchar(100),
 ADD COLUMN promotion_coupon_code varchar(100),
 ADD COLUMN promotion_name varchar(255),
 ADD COLUMN promotion_description text,
 ADD COLUMN promotion_type varchar(30) CHECK (promotion_type IN ('COUPON','AUTO','BUY_X_GET_Y','FREE_SHIPPING')),
 ADD COLUMN promotion_discount_type varchar(20) CHECK (promotion_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN promotion_discount_value numeric(15,2),
 ADD COLUMN promotion_discount_amount numeric(15,2);

ALTER TABLE sale_product
 ADD COLUMN line_gross_amount numeric(15,2),
 ADD COLUMN line_discount_amount numeric(15,2),
 ADD COLUMN line_tax_amount numeric(15,2),
 ADD COLUMN line_net_amount numeric(15,2);

ALTER TABLE purchase
 ADD COLUMN cashier_id bigint,
 ADD COLUMN pos_terminal_id varchar(100),
 ADD COLUMN source varchar(50) CHECK (source IN ('MANUAL','IMPORT','WEB','MOBILE','POS','OTHER')),
 ADD COLUMN invoice_number varchar(100),
 ADD COLUMN receipt_number varchar(100),
 ADD COLUMN supplier_invoice_number varchar(100),
 ADD COLUMN order_discount_type varchar(20) CHECK (order_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN rounding_amount numeric(10,2),
 ADD COLUMN grand_total_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_base_currency numeric(15,2),
 ADD COLUMN due_amount_txn_currency numeric(15,2),
 ADD COLUMN due_amount_base_currency numeric(15,2),
 ADD COLUMN payment_status varchar(30) CHECK (payment_status IN ('PENDING','AUTHORIZED','CAPTURED','PAID','PARTIALLY_PAID',
  'UNPAID','FAILED','CANCELLED','REFUNDED','PARTIALLY_REFUNDED'));

ALTER TABLE purchase_return
 ADD COLUMN cashier_id bigint,
 ADD COLUMN pos_terminal_id varchar(100),
 ADD COLUMN source varchar(50) CHECK (source IN ('MANUAL','IMPORT','WEB','MOBILE','POS','OTHER')),
 ADD COLUMN invoice_number varchar(100),
 ADD COLUMN receipt_number varchar(100),
 ADD COLUMN supplier_invoice_number varchar(100),
 ADD COLUMN order_discount_type varchar(20) CHECK (order_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN rounding_amount numeric(10,2),
 ADD COLUMN grand_total_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_base_currency numeric(15,2),
 ADD COLUMN due_amount_txn_currency numeric(15,2),
 ADD COLUMN due_amount_base_currency numeric(15,2),
 ADD COLUMN payment_status varchar(30) CHECK (payment_status IN ('PENDING','AUTHORIZED','CAPTURED','PAID','PARTIALLY_PAID',
  'UNPAID','FAILED','CANCELLED','REFUNDED','PARTIALLY_REFUNDED'));

ALTER TABLE sale_return
 ADD COLUMN cashier_id bigint,
 ADD COLUMN pos_terminal_id varchar(100),
 ADD COLUMN source varchar(255) CHECK (source IN ('MANUAL','IMPORT','WEB','MOBILE','POS','OTHER')),
 ADD COLUMN invoice_number varchar(100),
 ADD COLUMN receipt_number varchar(100),
 ADD COLUMN return_reason text,
 ADD COLUMN order_discount_type varchar(20) CHECK (order_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN rounding_amount numeric(10,2),
 ADD COLUMN grand_total_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_txn_currency numeric(15,2),
 ADD COLUMN paid_amount_base_currency numeric(15,2),
 ADD COLUMN due_amount_txn_currency numeric(15,2),
 ADD COLUMN due_amount_base_currency numeric(15,2),
 ADD COLUMN payment_status varchar(30) CHECK (payment_status IN ('PENDING','AUTHORIZED','CAPTURED','PAID','PARTIALLY_PAID',
  'UNPAID','FAILED','CANCELLED','REFUNDED','PARTIALLY_REFUNDED')),
 ADD COLUMN applied_promotion_id bigint REFERENCES promotions(id),
 ADD COLUMN promotion_coupon_code varchar(50),
 ADD COLUMN promotion_discount_type varchar(20) CHECK (promotion_discount_type IN ('PERCENTAGE','FIXED','FREE_ITEM','FREE_SHIPPING')),
 ADD COLUMN promotion_discount_amount numeric(15,2);

-- Tax snapshot taken at transaction time (no legacy source).
ALTER TABLE sale_product
 ADD COLUMN tax_name varchar(100),
 ADD COLUMN tax_category varchar(50) CHECK (tax_category IN ('VAT','GST','TDS','SERVICE_TAX','CUSTOM')),
 ADD COLUMN tax_rate numeric(5,3),
 ADD COLUMN tax_inclusion_type varchar(50) CHECK (tax_inclusion_type IN ('INCLUSIVE','EXCLUSIVE')),
 ADD COLUMN tax_application_order varchar(50) CHECK (tax_application_order IN ('BEFORE_DISCOUNT','AFTER_DISCOUNT'));
ALTER TABLE purchase_product
 ADD COLUMN tax_name varchar(100),
 ADD COLUMN tax_category varchar(50) CHECK (tax_category IN ('VAT','GST','TDS','SERVICE_TAX','CUSTOM')),
 ADD COLUMN tax_rate numeric(5,3),
 ADD COLUMN tax_inclusion_type varchar(50) CHECK (tax_inclusion_type IN ('INCLUSIVE','EXCLUSIVE')),
 ADD COLUMN tax_application_order varchar(50) CHECK (tax_application_order IN ('BEFORE_DISCOUNT','AFTER_DISCOUNT'));
ALTER TABLE purchase_return_product
 ADD COLUMN tax_name varchar(100),
 ADD COLUMN tax_category varchar(50) CHECK (tax_category IN ('VAT','GST','TDS','SERVICE_TAX','CUSTOM')),
 ADD COLUMN tax_rate numeric(5,3),
 ADD COLUMN tax_inclusion_type varchar(50) CHECK (tax_inclusion_type IN ('INCLUSIVE','EXCLUSIVE')),
 ADD COLUMN tax_application_order varchar(50) CHECK (tax_application_order IN ('BEFORE_DISCOUNT','AFTER_DISCOUNT'));
ALTER TABLE sale_return_product
 ADD COLUMN sub_total numeric(15,2),
 ADD COLUMN tax_name varchar(100),
 ADD COLUMN tax_category varchar(50) CHECK (tax_category IN ('VAT','GST','TDS','SERVICE_TAX','CUSTOM')),
 ADD COLUMN tax_rate numeric(5,3),
 ADD COLUMN tax_inclusion_type varchar(50) CHECK (tax_inclusion_type IN ('INCLUSIVE','EXCLUSIVE')),
 ADD COLUMN tax_application_order varchar(50) CHECK (tax_application_order IN ('BEFORE_DISCOUNT','AFTER_DISCOUNT'));

-- 3. Legacy columns no longer written by the entities (ambiguous or moved; data kept) ----------------
ALTER TABLE users ALTER COLUMN username DROP NOT NULL,
 ALTER COLUMN firstname DROP NOT NULL,
 ALTER COLUMN lastname DROP NOT NULL;
ALTER TABLE sale ALTER COLUMN is_refund DROP NOT NULL;
ALTER TABLE sale_product ALTER COLUMN product_discount DROP NOT NULL,
 ALTER COLUMN product_tax DROP NOT NULL;
ALTER TABLE product_taxes ALTER COLUMN is_inclusive DROP NOT NULL;
ALTER TABLE payment_transaction_logs ALTER COLUMN success DROP NOT NULL;

-- Legacy source values (POS/WEB/APP) are widened to the current SaleSource enum; APP rows stay valid.
ALTER TABLE sale DROP CONSTRAINT IF EXISTS sale_source_check;
ALTER TABLE sale ADD CONSTRAINT sale_source_check CHECK (source IN ('MANUAL','IMPORT','WEB','MOBILE','POS','OTHER','APP'));

-- 4. Entity NOT NULL where no NULLs remain -----------------------------------------------------------
DO $$
DECLARE
 col text[];
 has_nulls boolean;
BEGIN
 FOREACH col SLICE 1 IN ARRAY ARRAY[
  ['sale_return','source'],
  ['payment_transaction_logs','status'],
  ['sale_product','line_gross_amount'], ['sale_product','line_discount_amount'],
  ['sale_product','line_tax_amount'], ['sale_product','line_net_amount'],
  ['sale_product','tax_name'], ['sale_product','tax_category'], ['sale_product','tax_rate'],
  ['sale_product','tax_inclusion_type'], ['sale_product','tax_application_order'],
  ['purchase_product','discount'], ['purchase_product','tax_amount'],
  ['purchase_product','tax_name'], ['purchase_product','tax_category'], ['purchase_product','tax_rate'],
  ['purchase_product','tax_inclusion_type'], ['purchase_product','tax_application_order'],
  ['purchase_return_product','tax_name'], ['purchase_return_product','tax_category'],
  ['purchase_return_product','tax_rate'], ['purchase_return_product','tax_inclusion_type'],
  ['purchase_return_product','tax_application_order'],
  ['sale_return_product','discount'], ['sale_return_product','tax_amount'], ['sale_return_product','sub_total'],
  ['sale_return_product','tax_name'], ['sale_return_product','tax_category'], ['sale_return_product','tax_rate'],
  ['sale_return_product','tax_inclusion_type'], ['sale_return_product','tax_application_order']]
 LOOP
  EXECUTE format('SELECT EXISTS (SELECT 1 FROM %I WHERE %I IS NULL)', col[1], col[2]) INTO has_nulls;
  IF has_nulls THEN
   RAISE NOTICE 'V8: %.% left nullable: legacy rows have no derivable value', col[1], col[2];
  ELSE
   EXECUTE format('ALTER TABLE %I ALTER COLUMN %I SET NOT NULL', col[1], col[2]);
  END IF;
 END LOOP;
END $$;

-- V5 recreated ck_onboarding_session_state without PAYMENT_COMPLETED/COMPLETED; V6 added the wider
-- onboarding_sessions_state_check beside it instead of replacing it, so both states were rejected.
ALTER TABLE onboarding_sessions DROP CONSTRAINT IF EXISTS ck_onboarding_session_state;
