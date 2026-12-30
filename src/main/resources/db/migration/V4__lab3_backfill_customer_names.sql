UPDATE customers
SET full_name = full_name
WHERE first_name IS NULL OR last_name IS NULL;

ALTER TABLE customers VALIDATE CONSTRAINT customers_names_present;

CREATE UNIQUE INDEX customers_name_contact_idx
    ON customers (first_name, last_name, address, phone) NULLS NOT DISTINCT;
