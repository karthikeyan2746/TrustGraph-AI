package com.trustgraph.repository;

import com.trustgraph.entity.User;
import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    @Query("select count(u) from User u where u.role.name = :role")
    long countByRoleName(@Param("role") String role);
    @Query("select u from User u where (:role = '' or u.role.name = :role) and (:q = '' or lower(u.email) like lower(concat('%', :q, '%')) or lower(u.fullName) like lower(concat('%', :q, '%')))")
    Page<User> search(@Param("role") String role, @Param("q") String q, Pageable pageable);
}
