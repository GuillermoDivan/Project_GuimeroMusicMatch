package com.guimero.musicmatch.domain.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.util.UUID;

/** Tombstone sin punto ni historial: evita ABA tras borrar/recrear ubicación. */
@Entity
@Table(name = "user_location_states")
@Getter
@NoArgsConstructor
public class UserLocationState {
    @Id @Column(name = "user_id") private Long userId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_location_state_owner"))
    @Getter(lombok.AccessLevel.NONE)
    private User owner;
    @Column(nullable = false, length = 36) private String revision;
    public UserLocationState(Long userId) { this.userId = userId; rotate(); }
    public void rotate() { revision = UUID.randomUUID().toString(); }
    public String etag() { return "\"" + revision + "\""; }
}
