DROP TRIGGER sync_customer_names ON customers;
DROP FUNCTION sync_customer_names();

ALTER TABLE customers
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL,
    DROP COLUMN full_name;

ALTER TABLE customers DROP CONSTRAINT customers_names_present;
