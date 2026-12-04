package com.codeinspector.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.codeinspector.entity.AppRole;
import com.codeinspector.entity.AppUser;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	Optional<AppUser> findByEmailIgnoreCase(String email);

	Optional<AppUser> findByGithubLoginIgnoreCase(String githubLogin);

	boolean existsByEmailIgnoreCase(String email);

	Page<AppUser> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrGithubLoginContainingIgnoreCase(
			String fullName, String email, String githubLogin, Pageable pageable);

	long countByRole(AppRole role);

	@Query("select u from AppUser u where lower(u.fullName) like lower(concat('%', :q, '%'))"
			+ " or lower(u.email) like lower(concat('%', :q, '%'))"
			+ " or lower(coalesce(u.githubLogin, '')) like lower(concat('%', :q, '%'))")
	Page<AppUser> search(@Param("q") String q, Pageable pageable);
}
