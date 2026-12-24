
package com.vidyasetu.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

// import com.fasterxml.jackson.databind.JsonNode;
import tools.jackson.databind.JsonNode;

import com.vidyasetu.auth.model.UserAccount;
import com.vidyasetu.auth.model.UserRole;
import com.vidyasetu.cloudflare.CloudflareD1Client;

@Repository
public class D1UserRepository implements UserRepository {

    private final CloudflareD1Client d1Client;

    public D1UserRepository(CloudflareD1Client d1Client) {
        this.d1Client = d1Client;
    }

    @Override
    public Optional<UserAccount> findByEmail(String email) {
        return d1Client.queryRows(
                "SELECT id, full_name, email, password_hash, role, session_version FROM users WHERE email = ? LIMIT 1",
                List.<Object>of(email)
        ).stream()
         .findFirst()
         .map(this::toUser);
    }

    @Override
    public Optional<UserAccount> findById(String id) {
        return d1Client.queryRows(
                "SELECT id, full_name, email, password_hash, role, session_version FROM users WHERE id = ? LIMIT 1",
                List.<Object>of(id)
        ).stream()
         .findFirst()
         .map(this::toUser);
    }

    @Override
    public Optional<UserAccount> findByProfileId(String profileId) {
        return d1Client.queryRows(
                "SELECT id, full_name, email, password_hash, role, session_version FROM users"
                        + " WHERE id IN ("
                        + "SELECT user_id FROM student_profiles WHERE id = ?"
                        + " UNION SELECT user_id FROM teacher_profiles WHERE id = ?"
                        + ") LIMIT 1",
                List.<Object>of(profileId, profileId)
        ).stream()
         .findFirst()
         .map(this::toUser);
    }

    @Override
    public boolean insert(UserAccount user) {
        long changes = d1Client.changes(
                "INSERT INTO users (id, full_name, email, password_hash, role) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT(email) DO NOTHING",
                List.<Object>of(
                        user.id(),
                        user.fullName(),
                        user.email(),
                        user.passwordHash(),
                        user.role().name()
                )
        );

        return changes == 1;
    }

    @Override
    public boolean updatePassword(String id, String passwordHash) {
        return d1Client.changes(
                "UPDATE users SET password_hash = ?, session_version = session_version + 1 WHERE id = ?",
                List.<Object>of(passwordHash, id)
        ) == 1;
    }

    private UserAccount toUser(JsonNode row) {
        return new UserAccount(
                requiredText(row, "id"),
                requiredText(row, "full_name"),
                requiredText(row, "email"),
                requiredText(row, "password_hash"),
                UserRole.valueOf(requiredText(row, "role")),
                requiredSessionVersion(row)
        );
    }

    private long requiredSessionVersion(JsonNode row) {
        JsonNode version = row.get("session_version");
        if (version == null || !version.isIntegralNumber() || !version.canConvertToLong()
                || version.asLong() < 0) {
            throw new IllegalStateException("Cloudflare D1 user row has invalid session_version.");
        }
        return version.asLong();
    }

    private String requiredText(JsonNode row, String name) {
        JsonNode value = row.get(name);

        if (value == null || !value.isTextual()) {
            throw new IllegalStateException(
                    "Cloudflare D1 user row is missing " + name + "."
            );
        }

        return value.asText();
    }
}
