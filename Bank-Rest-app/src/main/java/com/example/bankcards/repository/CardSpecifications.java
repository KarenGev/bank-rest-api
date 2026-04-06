package com.example.bankcards.repository;

import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.User;
import org.springframework.data.jpa.domain.Specification;

public interface CardSpecifications {

    static Specification<Card> withFilter(User owner, CardStatus status, String cardNumberHash) {
        return Specification.where(byOwner(owner))
                .and(byStatus(status))
                .and(byCardNumberHash(cardNumberHash));
    }

    static Specification<Card> withFilter(String ownerUsername, CardStatus status, String cardNumberHash) {
        return Specification.where(byOwnerUsername(ownerUsername))
                .and(byStatus(status))
                .and(byCardNumberHash(cardNumberHash));
    }

    static Specification<Card> byOwner(User owner) {
        return owner == null ? null :
                (root, query, cb) -> cb.equal(root.get("owner"), owner);
    }

    static Specification<Card> byOwnerUsername(String ownerUsername) {
        return ownerUsername == null ? null :
                (root, query, cb) ->
                        cb.equal(root.get("owner").get("username"), ownerUsername);
    }

    static Specification<Card> byStatus(CardStatus status) {
        return status == null ? null :
                (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    static Specification<Card> byCardNumberHash(String cardNumberHash) {
        return cardNumberHash == null || cardNumberHash.trim().isEmpty() ? null :
                (root, query, cb) -> cb.equal(root.get("cardNumberHash"), cardNumberHash);
    }
}
