package com.mubashir.springbootlearning;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BasicTest {

    @Test
    void shouldAddTwoNumbers() {
        // Arrange
        int firstNumber = 2;
        int secondNumber = 3;

        // Act
        int result = firstNumber + secondNumber;

        // Assert
        assertEquals(5, result);
    }
}
