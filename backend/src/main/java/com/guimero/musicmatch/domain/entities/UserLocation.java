package com.guimero.musicmatch.domain.entities;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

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
    @JdbcTypeCode(SqlTypes.LOCAL_DATE_TIME)
    @Column(nullable = false) private LocalDateTime receivedAt;
    @JdbcTypeCode(SqlTypes.LOCAL_DATE_TIME)
    @Column(nullable = false) private LocalDateTime expiresAt;

    public UserLocation(Long userId, BigDecimal latitude, BigDecimal longitude, LocalDateTime receivedAt) {
        this.userId = userId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.receivedAt = receivedAt;
        this.expiresAt = receivedAt.plusHours(720);
    }
}
