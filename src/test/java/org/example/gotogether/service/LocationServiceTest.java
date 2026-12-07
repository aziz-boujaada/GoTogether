package org.example.gotogether.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.example.gotogether.dto.response.LocationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class LocationServiceTest {
    private MockRestServiceServer photonServer;
    private LocationService locationService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://photon.test/api/");
        photonServer = MockRestServiceServer.bindTo(builder).build();
        locationService = new LocationService(builder.build(), 30, 720);
    }

    @Test
    void searchesMoroccoAndReturnsOnlyCitiesTownsAndVillagesWithCoordinates() {
        photonServer.expect(requestTo("https://photon.test/api/?q=Casablanca&countrycode=MA&lang=fr&limit=20"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("countrycode", "MA"))
                .andRespond(withSuccess("""
                        {
                          "features": [
                            {
                              "properties": {
                                "osm_key": "place",
                                "osm_value": "city",
                                "osm_type": "R",
                                "osm_id": 4072985,
                                "name": "Casablanca",
                                "state": "Casablanca-Settat",
                                "countrycode": "MA"
                              },
                              "geometry": {"coordinates": [-7.6200284, 33.5945144]}
                            },
                            {
                              "properties": {
                                "osm_key": "place",
                                "osm_value": "town",
                                "osm_type": "N",
                                "osm_id": 42,
                                "name": "Berrechid",
                                "countrycode": "MA"
                              },
                              "geometry": {"coordinates": [-7.58, 33.26]}
                            },
                            {
                              "properties": {
                                "osm_key": "place",
                                "osm_value": "village",
                                "osm_type": "N",
                                "osm_id": 43,
                                "name": "Small village",
                                "countrycode": "MA"
                              },
                              "geometry": {"coordinates": [-7.5, 33.3]}
                            },
                            {
                              "properties": {
                                "osm_key": "place",
                                "osm_value": "state",
                                "osm_type": "R",
                                "osm_id": 2,
                                "name": "Casablanca-Settat",
                                "countrycode": "MA"
                              },
                              "geometry": {"coordinates": [-7.9, 33.2]}
                            },
                            {
                              "properties": {
                                "osm_key": "place",
                                "osm_value": "city",
                                "osm_type": "R",
                                "osm_id": 3,
                                "name": "Foreign city",
                                "countrycode": "FR"
                              },
                              "geometry": {"coordinates": [2.3, 48.8]}
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        var results = locationService.search("  Casablanca  ", "127.0.0.1");

        assertEquals(3, results.size());
        assertEquals(
                new LocationResponse("Casablanca", "Casablanca-Settat", 33.5945144, -7.6200284, "R:4072985"),
                results.get(0)
        );
        assertEquals("Berrechid", results.get(1).name());
        assertEquals("N:42", results.get(1).sourceId());
        assertEquals("Small village", results.get(2).name());
        photonServer.verify();
    }

    @Test
    void cachesNormalizedQueriesAndAvoidsRepeatedPhotonRequests() {
        photonServer.expect(requestTo("https://photon.test/api/?q=Rabat&countrycode=MA&lang=fr&limit=20"))
                .andRespond(withSuccess("{\"features\":[]}", MediaType.APPLICATION_JSON));

        assertEquals(locationService.search("Rabat", "127.0.0.1"), locationService.search(" rabat ", "127.0.0.1"));

        photonServer.verify();
    }

    @Test
    void enforcesPerClientRateLimit() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://photon.test/api/");
        MockRestServiceServer limitedPhotonServer = MockRestServiceServer.bindTo(builder).build();
        LocationService limitedService = new LocationService(
                builder.build(),
                1,
                720
        );
        limitedPhotonServer.expect(requestTo("https://photon.test/api/?q=Rabat&countrycode=MA&lang=fr&limit=20"))
                .andRespond(withSuccess("{\"features\":[]}", MediaType.APPLICATION_JSON));

        limitedService.search("Rabat", "127.0.0.1");
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> limitedService.search("Salé", "127.0.0.1")
        );

        assertEquals(429, exception.getStatusCode().value());
        limitedPhotonServer.verify();
    }

    @Test
    void reportsProviderFailuresAsBadGateway() {
        photonServer.expect(requestTo("https://photon.test/api/?q=Rabat&countrycode=MA&lang=fr&limit=20"))
                .andRespond(withServerError());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> locationService.search("Rabat", "127.0.0.1")
        );

        assertEquals(502, exception.getStatusCode().value());
        photonServer.verify();
    }
}
