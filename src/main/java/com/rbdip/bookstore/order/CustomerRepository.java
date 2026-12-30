package com.rbdip.bookstore.order;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface CustomerRepository extends Repository<Customer, Long> {

    @Query(value = """
            INSERT INTO customers (first_name, last_name, address, phone)
            VALUES (:firstName, :lastName, :address, :phone)
            ON CONFLICT (first_name, last_name, address, phone)
            DO UPDATE SET first_name = EXCLUDED.first_name
            RETURNING id, first_name, last_name, address, phone
            """, nativeQuery = true)
    Customer findOrCreate(String firstName, String lastName, String address, String phone);

    default Customer findOrCreate(String fullName, String address, String phone) {
        int separator = fullName.indexOf(' ');
        if (separator < 0 || separator == fullName.length() - 1) {
            return findOrCreate(fullName, "", address, phone);
        }
        return findOrCreate(fullName.substring(0, separator), fullName.substring(separator + 1), address, phone);
    }
}
