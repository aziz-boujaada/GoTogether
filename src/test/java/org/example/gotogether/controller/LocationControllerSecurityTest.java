package org.example.gotogether.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.example.gotogether.config.SecurityConfig;
import org.example.gotogether.dto.response.LocationResponse;
import org.example.gotogether.repository.UserRepository;
import org.example.gotogether.security.JwtService;
import org.example.gotogether.service.LocationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LocationController.class)
@AutoConfigureMockMvc
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origin=http://localhost:3000")
class LocationControllerSecurityTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LocationService locationService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void locationSearchIsPublic() throws Exception {
        when(locationService.search("Casablanca", "127.0.0.1"))
                .thenReturn(List.of(new LocationResponse("Casablanca", "Casablanca-Settat", 33.59, -7.62, "R:1")));

        mockMvc.perform(get("/api/locations/search").param("q", "Casablanca"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Casablanca"))
                .andExpect(jsonPath("$[0].sourceId").value("R:1"));
    }

    @Test
    void existingProtectedRoutesRemainProtected() throws Exception {
        mockMvc.perform(get("/api/reservations/admin"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsFrontendPreflightWithAuthorizationHeader() throws Exception {
        mockMvc.perform(options("/api/locations/search")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "Authorization, Content-Type"));
    }
}
