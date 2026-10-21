package com.guimero.musicmatch.domain.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Último punto privado. Sin relación navegable desde User ni toString sensible. */
@Entity
@Table(name = "user_locations")
@Getter
@NoArgsConstructor
public class UserLocation {
    @Id @Column(name = "user_id") private Long userId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_location_owner"))
    @Getter(lombok.AccessLevel.NONE)
    private User owner;
    @Column(nullable = false, precision = 7, scale = 4) private BigDecimal latitude;
    @Column(nullable = false, precision = 7, scale = 4) private BigDecimal longitude;
    // Este recurso usa exclusivamente LocalDateTime en UTC (no la zona del host).
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    @Column(nullable = false) private LocalDateTime receivedAt;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LOCAL_DATE_TIME)
    @Column(nullable = false) private LocalDateTime expiresAt;

    public UserLocation(Long userId, BigDecimal latitude, BigDecimal longitude, LocalDateTime receivedAt) {
        this.userId = userId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.receivedAt = receivedAt;
        this.expiresAt = receivedAt.plusHours(720);
    }
}
