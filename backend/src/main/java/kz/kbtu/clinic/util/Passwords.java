package kz.kbtu.clinic.util;

import kz.kbtu.clinic.exception.ApiException;

import java.nio.charset.StandardCharsets;

public final class Passwords {
    private Passwords() {}

    /** At least 8 chars, one letter and one digit; BCrypt only reads the first 72 bytes, so cap at 72. */
    public static void validate(String password) {
        if (password == null || password.length() < 8) throw ApiException.badRequest("Password must be at least 8 characters");
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw ApiException.badRequest("Password is too long");
        boolean letter = password.chars().anyMatch(Character::isLetter);
        boolean digit = password.chars().anyMatch(Character::isDigit);
        if (!letter || !digit) throw ApiException.badRequest("Password must contain at least one letter and one digit");
    }
}
