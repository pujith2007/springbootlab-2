package edu.sst.campusequipmentlending.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update payload for {@code PATCH /api/listings/{id}}.
 * Omitted fields and explicit {@code null} values leave the existing stored value unchanged.
 */
public record EquipmentItemPatchRequest(
        @Size(max = 255, message = "Asset name must be at most 255 characters")
        String name,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        List<@NotBlank(message = "Tag must not be blank") @Size(max = 64, message = "Tag must be at most 64 characters") String> tags,

        @Positive(message = "Owner desk ID must be positive")
        Long ownerId
) {
}
