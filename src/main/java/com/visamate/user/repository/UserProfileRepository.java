package com.visamate.user.repository;

import com.visamate.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * PK = userId 이므로 findById(userId)로 바로 조회한다.
 */
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
}
