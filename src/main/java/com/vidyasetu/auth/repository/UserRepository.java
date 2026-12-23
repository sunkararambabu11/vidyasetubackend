package com.vidyasetu.auth.repository;

import java.util.Optional;

import com.vidyasetu.auth.model.UserAccount;

public interface UserRepository {
	Optional<UserAccount> findByEmail(String email);

	Optional<UserAccount> findById(String id);

	Optional<UserAccount> findByProfileId(String profileId);

	boolean insert(UserAccount user);

	boolean updatePassword(String id, String passwordHash);
}
