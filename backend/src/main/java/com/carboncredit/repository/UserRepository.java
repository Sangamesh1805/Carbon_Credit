package com.carboncredit.repository;

import com.carboncredit.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    org.springframework.data.domain.Page<User> findByCompanyId(Long companyId, org.springframework.data.domain.Pageable pageable);

    Optional<User> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByEmail(String email);
}
