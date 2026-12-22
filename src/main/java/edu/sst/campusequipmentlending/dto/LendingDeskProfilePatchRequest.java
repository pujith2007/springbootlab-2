package edu.sst.campusequipmentlending.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update payload for {@code PATCH /api/profiles/{id}}.
 * Omitted fields and explicit {@code null} values leave the existing stored value unchanged.
 */
public record LendingDeskProfilePatchRequest(
        @Size(max = 255, message = "Desk name must be at most 255 characters")
        String name,

        @Email(message = "Contact email must be a valid email address")
        @Size(max = 255, message = "Contact email must be at most 255 characters")
        String email,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        List<@NotBlank(message = "Tag must not be blank") @Size(max = 64, message = "Tag must be at most 64 characters") String> tags
) {
}
