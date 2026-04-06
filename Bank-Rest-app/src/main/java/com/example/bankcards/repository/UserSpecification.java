package com.example.bankcards.repository;

import com.example.bankcards.dto.user.UserFilter;
import com.example.bankcards.entity.RoleType;
import com.example.bankcards.entity.User;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

public interface UserSpecification {

    static Specification<User> withFilter(UserFilter filter) {
        return Specification.where(byUserId(filter.getUserId()))
                .and(byUsername(filter.getUsername()))
                .and(byRole(filter.getRole()));
    }

    static Specification<User> byRole(String role) {
        return role == null ? null :
                (root, query, cb) -> {
                    var rolesJoin = root.join("roles", JoinType.INNER);
                    return cb.equal(rolesJoin, RoleType.valueOf(role));
                };
    }

    static Specification<User> byUsername(String username) {
        return username == null ? null :
                (root, query, cb) -> cb.like(
                        cb.lower(root.get("username")),
                        "%" + username.toLowerCase() + "%"
                );
    }

    static Specification<User> byUserId(Long userId) {
        return userId == null ? null :
                (root, query, cb) -> cb.equal(root.get("userId"), userId);
    }

}
