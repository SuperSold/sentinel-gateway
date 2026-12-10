package com.mubashir.springbootlearning.repository;

import com.mubashir.springbootlearning.entity.User;
import java.util.Optional;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldLoadUserRepository() {
        assertNotNull(userRepository);
    }

    @Test
    void shouldSaveAndRetrieveUser() {
        // Arrange
        User user = new User();
        user.setName("Integration Test User");
        user.setEmail("integration-test@example.com");
        user.setPassword("test-password");
        user.setRole("USER");

        // Act: Save the user
        User savedUser = userRepository.save(user);

        // Retrieve the saved user by its generated ID
        User retrievedUser = userRepository.findById(savedUser.getId())
                .orElseThrow();

        // Assert
        assertNotNull(savedUser.getId());
        assertEquals("Integration Test User", retrievedUser.getName());
        assertEquals("integration-test@example.com", retrievedUser.getEmail());
        assertEquals("USER", retrievedUser.getRole());
    }

    @Test
    void shouldFindUserByEmail() {
        // Arrange
        User user = new User();
        user.setName("Peter Parker");
        user.setEmail("peter-repository-test@example.com");
        user.setPassword("test-password");
        user.setRole("USER");

        userRepository.save(user);

        // Act
        Optional<User> result = userRepository.findByEmail(
                "peter-repository-test@example.com"
        );

        // Assert
        assertTrue(result.isPresent());
        assertEquals("Peter Parker", result.get().getName());
    }


}
