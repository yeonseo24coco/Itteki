package com.visamate.user.repository;

import com.visamate.user.entity.Role;
import com.visamate.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByWithdrawnAtIsNull();

    long countByWithdrawnAtIsNotNull();

    /** [from, to) 사이 가입 수 (탈퇴 회원 포함) */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);

    boolean existsByRole(Role role);
}
