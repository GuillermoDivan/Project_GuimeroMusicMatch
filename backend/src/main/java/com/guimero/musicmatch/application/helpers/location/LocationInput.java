package com.guimero.musicmatch.application.helpers.location;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;

/** No record/toString: el par sólo vive en tránsito hacia su almacén privado. */
public final class LocationInput {
    private final BigDecimal latitude;
    private final BigDecimal longitude;
    public LocationInput(Map<String, Object> body) {
        if (body == null || !body.keySet().equals(Set.of("latitude", "longitude", "consent"))
                || !Boolean.TRUE.equals(body.get("consent"))) throw invalid();
        latitude = coordinate(body.get("latitude"), 90);
        longitude = coordinate(body.get("longitude"), 180);
    }
    private static BigDecimal coordinate(Object value, int limit) {
        if (!(value instanceof Number number)) throw invalid();
        double n = number.doubleValue();
        if (!Double.isFinite(n) || n < -limit || n > limit) throw invalid();
        BigDecimal decimal = value instanceof BigDecimal d ? d : new BigDecimal(number.toString());
        if (decimal.abs().compareTo(BigDecimal.valueOf(limit)) > 0) throw invalid();
        return decimal.setScale(4, RoundingMode.HALF_UP);
    }
    public BigDecimal latitude() { return latitude; }
    public BigDecimal longitude() { return longitude; }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Ubicación no válida."); }
}
