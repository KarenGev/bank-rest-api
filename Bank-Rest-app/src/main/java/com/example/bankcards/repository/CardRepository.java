package com.example.bankcards.repository;

import com.example.bankcards.entity.Card;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface CardRepository extends JpaRepository<Card, Long>, JpaSpecificationExecutor<Card> {


    boolean existsByCardNumberHash(String cardNumberHash);


    @Query("SELECT c FROM Card c WHERE c.cardNumberHash = :hash AND c.owner.username = :username")
    Optional<Card> findByCardNumberHashAndOwnerUsername(@Param("hash") String cardNumberHash,
                                                        @Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM Card c WHERE c.cardId = :id")
    Optional<Card> findByIdForUpdate(@Param("id") Long id);
}
