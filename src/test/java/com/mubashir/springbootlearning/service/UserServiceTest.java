package com.mubashir.springbootlearning.service;

import com.mubashir.springbootlearning.dto.UserRequest;
import com.mubashir.springbootlearning.dto.UserResponse;
import com.mubashir.springbootlearning.entity.User;
import com.mubashir.springbootlearning.exception.EmailAlreadyExistsException;
import com.mubashir.springbootlearning.exception.UserNotFoundException;
import com.mubashir.springbootlearning.repository.UserRepository;
import static org.mockito.ArgumentMatchers.argThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private RefreshTokenService refreshTokenService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        refreshTokenService = mock(RefreshTokenService.class);

        userService = new UserService(
                userRepository,
                passwordEncoder,
                refreshTokenService
        );
    }


    @Test
    void shouldThrowExceptionWhenUpdatingToAnotherUsersEmail() {

        // Arrange: the user we want to update
        User userToUpdate = new User();
        userToUpdate.setId(1L);
        userToUpdate.setName("Peter Parker");
        userToUpdate.setEmail("peter@gmail.com");

        // Another user already owns the requested email
        User existingUser = new User();
        existingUser.setId(2L);
        existingUser.setName("Tony Stark");
        existingUser.setEmail("tony@gmail.com");

        UserRequest request = new UserRequest();
        request.setName("Peter Parker");
        request.setEmail("tony@gmail.com");
        request.setPassword("Password123!");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(userToUpdate));

        when(userRepository.findByEmail("tony@gmail.com"))
                .thenReturn(Optional.of(existingUser));

        // Act and Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.updateUser(1L, request)
        );

        // Verify that no update was saved
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldDeleteRefreshTokensBeforeDeletingUser() {

        // Arrange
        User user = new User();
        user.setId(1L);
        user.setName("Peter Parker");
        user.setEmail("peter@gmail.com");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        // Act
        userService.deleteUser(1L);

        // Assert: verify deletion order
        var order = inOrder(refreshTokenService, userRepository);

        order.verify(refreshTokenService).deleteByUser(user);
        order.verify(userRepository).delete(user);
    }

    @Test
    void shouldReturnAllUsers() {
        // Arrange: Create two users
        User user1 = new User();
        user1.setId(1L);
        user1.setName("Peter Parker");
        user1.setEmail("peter@gmail.com");

        User user2 = new User();
        user2.setId(2L);
        user2.setName("Tony Stark");
        user2.setEmail("tony@gmail.com");

        when(userRepository.findAll())
                .thenReturn(java.util.List.of(user1, user2));

        // Act: Call the service
        var result = userService.getAllUsers();

        // Assert: Verify the returned data
        assertEquals(2, result.size());
        assertEquals("Peter Parker", result.get(0).getName());
        assertEquals("Tony Stark", result.get(1).getName());

        verify(userRepository).findAll();
    }



    @Test
    void shouldThrowExceptionWhenUpdatingNonExistingUser() {

        // Arrange
        UserRequest request = new UserRequest();
        request.setName("Peter Parker");
        request.setEmail("peter@gmail.com");
        request.setPassword("Password123!");

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(
                UserNotFoundException.class,
                () -> userService.updateUser(99L, request)
        );

        // The user wasn't found, so nothing should be saved
        verify(userRepository, never()).save(any(User.class));
    }



    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {

        // Arrange
        UserRequest request = new UserRequest();
        request.setName("Tony");
        request.setEmail("tony@gmail.com");
        request.setPassword("Password123!");

        when(userRepository.findByEmail("tony@gmail.com"))
                .thenReturn(Optional.of(new User()));

        // Act and Assert
        assertThrows(
                EmailAlreadyExistsException.class,
                () -> userService.createUser(request)
        );

        // Verify no user was saved
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldCreateUserSuccessfully() {

        // Arrange
        UserRequest request = new UserRequest();
        request.setName("Peter Parker");
        request.setEmail("peter@gmail.com");
        request.setPassword("Password123!");

        when(userRepository.findByEmail("peter@gmail.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("Password123!"))
                .thenReturn("hashed-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(10L);
                    return user;
                });

        // Act
        UserResponse response = userService.createUser(request);

        // Assert
        assertEquals(10L, response.getId());
        assertEquals("Peter Parker", response.getName());
        assertEquals("peter@gmail.com", response.getEmail());

        // Verify password encoding and saving
        verify(passwordEncoder).encode("Password123!");
        verify(userRepository).save(any(User.class));
        verify(userRepository).save(argThat(user ->
                "Peter Parker".equals(user.getName())
                        && "peter@gmail.com".equals(user.getEmail())
                        && "hashed-password".equals(user.getPassword())
                        && "USER".equals(user.getRole())
        ));
    }
}
