package com.guimero.musicmatch.domain.entities.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.ArrayList;
import java.util.List;
import java.nio.charset.StandardCharsets;

@Converter
public class LongListConverter implements AttributeConverter<List<Long>, byte[]> {
    @Override
    public byte[] convertToDatabaseColumn(List<Long> attribute) {
        if (attribute != null) {
            StringBuilder builder = new StringBuilder();

            for (Long number : attribute) {
                builder.append(number).append(",");
            }

            return builder.toString().getBytes(StandardCharsets.UTF_8);
        }
        return null;
    }

    @Override
    public List<Long> convertToEntityAttribute(byte[] dbData) {
        if (dbData == null) return null;
        String dataString = new String(dbData, StandardCharsets.UTF_8).trim();
        boolean bracketed = dataString.startsWith("[") && dataString.endsWith("]");
        if (bracketed) dataString = dataString.substring(1, dataString.length() - 1).trim();

        List<Long> longList = new ArrayList<>();
        if (dataString.isEmpty()) return longList;

        String[] values = dataString.split(",", -1);
        int length = values.length;
        // El writer existente termina en coma; no descartar huecos internos ni datos corruptos.
        if (!bracketed && length > 1 && values[length - 1].isEmpty()) length--;
        for (int index = 0; index < length; index++) {
            longList.add(Long.parseLong(values[index].trim()));
        }
        return longList;
    }
}
