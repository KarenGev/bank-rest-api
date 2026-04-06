package com.example.bankcards.repository;


import com.example.bankcards.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {


    Optional<Transaction> findByTransactionUuid(String transactionUuid);


    @Query("""
            SELECT DISTINCT t FROM Transaction t 
            LEFT JOIN FETCH t.fromCard fc 
            LEFT JOIN FETCH t.toCard tc
            WHERE fc.owner.username = :username OR tc.owner.username = :username
            ORDER BY t.createdAt DESC
            """)
    Page<Transaction> findByUserUsername(@Param("username") String username, Pageable pageable);
}

