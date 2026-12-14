package com.brotherselectronics.orderregistration.identity.dtos;

import com.brotherselectronics.orderregistration.identity.validation.MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Public sign-up of a CUSTOMER. On purpose there is no {@code authorities} field: the profile is decided
 * by the server, so an anonymous caller cannot ask for ADMIN. Unknown JSON fields are ignored.
 *
 * @param password at most 72 bytes, because BCrypt refuses to encode more than that
 */
public record CustomerSignUpRequestDTO(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(min = 8, max = 72) @MaxBytes(72) String password,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email) {
}
