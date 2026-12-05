package chronosnexus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RouteTest {
    private final Planet source = new Planet("Aster");
    private final Planet destination = new Planet("Borealis");

    @Test
    void storesAllRouteAttributes() {
        Route route = new Route(source, destination, 15, 10, 8, 15, 25, 0.12, 500, 0.04, false);

        assertAll(
                () -> assertEquals(source, route.source()),
                () -> assertEquals(destination, route.destination()),
                () -> assertEquals(15, route.distance()),
                () -> assertEquals(10.0, route.travelTimeHours()),
                () -> assertEquals(8.0, route.minTravelTimeHours()),
                () -> assertEquals(15.0, route.maxTravelTimeHours()),
                () -> assertEquals(25.0, route.fuelCost()),
                () -> assertEquals(0.12, route.risk()),
                () -> assertEquals(500, route.maximumCapacity()),
                () -> assertEquals(0.04, route.failureProbability()),
                () -> assertFalse(route.available()));
    }

    @Test
    void legacyConstructorSuppliesCompatibilityDefaults() {
        Route route = new Route(source, destination, 4);

        assertEquals(new Route(source, destination, 4, 0, 0, 0, 0, 0, 0, 0, true), route);
    }

    @Test
    void allowsZeroAndOneAtInclusiveBoundaries() {
        Route route = new Route(source, source, 0, 0, 0, 0, 0, 1, 0, 1, true);

        assertEquals(1.0, route.risk());
        assertEquals(1.0, route.failureProbability());
        assertEquals(source, route.destination());
    }

    @Test
    void rejectsNullEndpoints() {
        assertThrows(NullPointerException.class, () -> new Route(null, destination, 4));
        assertThrows(NullPointerException.class, () -> new Route(source, null, 4));
    }

    @ParameterizedTest
    @CsvSource({
            "-1, 10, 8, 15, 25, 0.12, 500, 0.04",
            "15, 10, 8, 15, 25, 0.12, -1, 0.04",
            "15, 10, -1, 15, 25, 0.12, 500, 0.04",
            "15, 7, 8, 15, 25, 0.12, 500, 0.04",
            "15, 16, 8, 15, 25, 0.12, 500, 0.04",
            "15, NaN, 8, 15, 25, 0.12, 500, 0.04",
            "15, 10, 8, Infinity, 25, 0.12, 500, 0.04",
            "15, 10, 8, 15, -1, 0.12, 500, 0.04",
            "15, 10, 8, 15, Infinity, 0.12, 500, 0.04",
            "15, 10, 8, 15, 25, -0.1, 500, 0.04",
            "15, 10, 8, 15, 25, 1.1, 500, 0.04",
            "15, 10, 8, 15, 25, NaN, 500, 0.04",
            "15, 10, 8, 15, 25, 0.12, 500, -0.1",
            "15, 10, 8, 15, 25, 0.12, 500, 1.1",
            "15, 10, 8, 15, 25, 0.12, 500, NaN"
    })
    void rejectsInvalidRouteMetrics(int distance, double expected, double min, double max,
                                    double fuel, double risk, int capacity, double failure) {
        assertThrows(IllegalArgumentException.class,
                () -> new Route(source, destination, distance, expected, min, max, fuel, risk,
                        capacity, failure, true));
    }
}
