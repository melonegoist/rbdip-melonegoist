package com.rbdip.bookstore.order;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface CustomerRepository extends Repository<Customer, Long> {

    @Query(value = """
            INSERT INTO customers (full_name, address, phone)
            VALUES (:fullName, :address, :phone)
            ON CONFLICT (full_name, address, phone) DO UPDATE SET full_name = EXCLUDED.full_name
            RETURNING *
            """, nativeQuery = true)
    Customer findOrCreate(String fullName, String address, String phone);
}
