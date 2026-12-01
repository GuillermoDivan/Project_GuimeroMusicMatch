package com.guimero.musicmatch.application.helpers.location;

import com.guimero.musicmatch.domain.entities.enums.Distance;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LocationInputTest {
    @Test void quantizesHalfUpAndAcceptsZeroAndBoundaries() {
        for(double lat : new double[]{0, -0.0,90,-90,12.34565,-12.34565}) {
            var input=new LocationInput(Map.of("latitude",lat,"longitude",180,"consent",true));
            assertEquals(4,input.latitude().scale());
            if(lat==0) assertEquals("0.0000",input.latitude().toPlainString());
            if(lat==12.34565) assertEquals("12.3457",input.latitude().toPlainString());
            if(lat==-12.34565) assertEquals("-12.3457",input.latitude().toPlainString());
        }
    }
    @Test void rejectsNonFiniteIncompleteUnknownAndFalseConsent() {
        for(double n : new double[]{Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,90.00001,-90.00001})
            assertThrows(IllegalArgumentException.class,()->new LocationInput(Map.of("latitude",n,"longitude",0,"consent",true)));
        for(Map<String,Object> body : List.<Map<String,Object>>of(Map.of(),Map.of("latitude",0,"longitude",0),
                Map.of("latitude",0,"longitude",0,"consent",false),Map.of("latitude",0,"longitude",0,"consent",true,"timestamp",1)))
            assertThrows(IllegalArgumentException.class,()->new LocationInput(body));
        assertThrows(IllegalArgumentException.class,()->new LocationInput(null));
    }
    @Test void radiusIdsRemainStableAndFinite() {
        assertArrayEquals(new int[]{5,25,100,500},Arrays.stream(Distance.values()).mapToInt(d->d.getKilometers()).toArray());
    }
}
