package net.arcatanium.regalo.model;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Size(max=36)
    private String userId;

    @Size(max=255)
    private String displayName;

    @Size(max=255)
    private String email;

    @Size(max=255)
    private String firstName;

    @Size(max=255)
    private String lastName;

    @Size(max=255)
    private String preferredName;

    @Size(max=255)
    private String username;

    @Size(max=64)
    private String role;

    private Boolean enabled;

    private List<Wishlist> wishlists;
}
