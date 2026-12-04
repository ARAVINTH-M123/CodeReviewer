package com.codeinspector.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.codeinspector.config.SecurityProperties;
import com.codeinspector.entity.AppRole;
import com.codeinspector.entity.AppUser;
import com.codeinspector.repository.AppUserRepository;

/**
 * Seeds the initial manager account on first startup. The credentials come
 * exclusively from environment variables (SEED_ADMIN_EMAIL /
 * SEED_ADMIN_PASSWORD); no default credentials exist in source code. The
 * seeded account must change its password on first login.
 */
@Component
public class SeedDataInitializer implements ApplicationRunner {

	private static final Logger logger = LoggerFactory.getLogger(SeedDataInitializer.class);

	private final AppUserRepository appUserRepository;
	private final PasswordEncoder passwordEncoder;
	private final SecurityProperties securityProperties;

	public SeedDataInitializer(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder,
			SecurityProperties securityProperties) {
		this.appUserRepository = appUserRepository;
		this.passwordEncoder = passwordEncoder;
		this.securityProperties = securityProperties;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (appUserRepository.count() > 0) {
			return;
		}

		String email = securityProperties.seedAdminEmail();
		String password = securityProperties.seedAdminPassword();
		if (email == null || email.isBlank() || password == null || password.isBlank()) {
			throw new IllegalStateException(
					"No user exists in the database and no seed administrator is configured. "
							+ "Set the SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD environment variables "
							+ "to create the initial manager account.");
		}

		AppUser admin = AppUser.create(email, passwordEncoder.encode(password), "Administrator", AppRole.MANAGER,
				null, true);
		appUserRepository.save(admin);
		logger.info("Seeded initial manager account from environment configuration.");
	}
}
