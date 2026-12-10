package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.dto.UserRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.mubashir.springbootlearning.exception.EmailAlreadyExistsException;

import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import({UserService.class, UserServiceIntegrationTest.TestConfig.class})
class UserServiceIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldRejectDuplicateEmailUsingRealRepository() {
        // Arrange: Save an existing user
        User existingUser = new User();
        existingUser.setName("Existing User");
        existingUser.setEmail("duplicate-test@example.com");
        existingUser.setPassword("existing-hash");
        existingUser.setRole("USER");

        userRepository.save(existingUser);

        UserRequest request = new UserRequest();
        request.setName("Another User");
        request.setEmail("duplicate-test@example.com");
        request.setPassword("another-password");

        // Act & Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.createUser(request)
        );
    }


    @Test
    void shouldCreateUserAndPersistItInDatabase() {
        // Arrange
        UserRequest request = new UserRequest();
        request.setName("Integration Test User");
        request.setEmail("service-integration@example.com");
        request.setPassword("test-password");

        when(passwordEncoder.encode("test-password"))
                .thenReturn("hashed-test-password");

        // Act
        UserResponse response = userService.createUser(request);

        // Assert
        assertEquals("Integration Test User", response.getName());
        assertEquals("service-integration@example.com", response.getEmail());

        User savedUser = userRepository
                .findById(response.getId())
                .orElseThrow();

        assertEquals("hashed-test-password", savedUser.getPassword());
        assertEquals("USER", savedUser.getRole());
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        PasswordEncoder passwordEncoder() {
            return mock(PasswordEncoder.class);
        }

        @Bean
        RefreshTokenService refreshTokenService() {
            return mock(RefreshTokenService.class);
        }
    }
}
