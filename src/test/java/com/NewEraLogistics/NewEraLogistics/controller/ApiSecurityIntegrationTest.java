package com.NewEraLogistics.NewEraLogistics.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedRequestsToProtectedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginWithoutCsrfTokenIsRejectedWith403() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"testadmin\",\"password\":\"TestAdmin@2026!\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullAuthenticatedShipmentLifecycleAndPublicTracking() throws Exception {
        // 1. Obtain CSRF cookie
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        // 2. Reject invalid credentials
        mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"testadmin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());

        // 3. Log in with provisioned test admin
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"testadmin\",\"password\":\"TestAdmin@2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("testadmin"))
                .andExpect(jsonPath("$.authenticated").value(true))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // 4. Verify /api/auth/me
        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("testadmin"));

        // 5. Create shipment
        String createPayload = """
                {
                  "customerName": "Apex Engineering",
                  "phoneNumber": "+91 98765 00001",
                  "source": "Mumbai",
                  "destination": "Bengaluru",
                  "material": "Precision Bearings",
                  "weight": 25.75
                }
                """;
        MvcResult createResult = mockMvc.perform(post("/api/admin/shipments")
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long shipmentId = createdNode.get("id").asLong();
        String trackingId = createdNode.get("trackingId").asText();
        assertThat(trackingId).startsWith("NEL-");

        // 6. Public tracking works without session and omits phoneNumber and internal id
        mockMvc.perform(get("/api/public/shipments/track/{trackingId}", trackingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingId").value(trackingId))
                .andExpect(jsonPath("$.customerName").value("Apex Engineering"))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.id").doesNotExist());

        // 7. Edit shipment preserves tracking ID
        String editPayload = """
                {
                  "customerName": "Apex Engineering Ltd",
                  "phoneNumber": "+91 98765 00002",
                  "source": "Mumbai",
                  "destination": "Hyderabad",
                  "material": "Precision Bearings (Boxed)",
                  "weight": 28.00
                }
                """;
        mockMvc.perform(put("/api/admin/shipments/{id}", shipmentId)
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingId").value(trackingId))
                .andExpect(jsonPath("$.destination").value("Hyderabad"));

        // 8. Invalid status jump is rejected
        mockMvc.perform(patch("/api/admin/shipments/{id}/tracking", shipmentId)
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":\"Hyderabad\",\"status\":\"DELIVERED\",\"description\":\"Invalid jump\"}"))
                .andExpect(status().isBadRequest());

        // 9. Valid progression including DELAYED recovery
        String[] updates = {
                "{\"location\":\"Mumbai Warehouse\",\"status\":\"PICKED_UP\",\"description\":\"Picked up\"}",
                "{\"location\":\"Pune Highway\",\"status\":\"IN_TRANSIT\",\"description\":\"En route\"}",
                "{\"location\":\"Solapur\",\"status\":\"DELAYED\",\"description\":\"Traffic delay\"}",
                "{\"location\":\"Hyderabad Hub\",\"status\":\"OUT_FOR_DELIVERY\",\"description\":\"Out for final delivery\"}"
        };
        for (String body : updates) {
            mockMvc.perform(patch("/api/admin/shipments/{id}/tracking", shipmentId)
                            .session(session)
                            .cookie(xsrfCookie)
                            .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        // 10. History retains every event in chronological order (1 booked + 4 updates = 5)
        mockMvc.perform(get("/api/admin/shipments/{id}/history", shipmentId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].status").value("BOOKED"))
                .andExpect(jsonPath("$[4].status").value("OUT_FOR_DELIVERY"));

        // 11. Cancel shipment records history and blocks further updates
        mockMvc.perform(patch("/api/admin/shipments/{id}/cancel", shipmentId)
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Customer cancelled\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(patch("/api/admin/shipments/{id}/tracking", shipmentId)
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":\"Hyderabad\",\"status\":\"DELIVERED\",\"description\":\"Should fail\"}"))
                .andExpect(status().isBadRequest());

        // 12. List/search/filter shipments endpoint
        mockMvc.perform(get("/api/admin/shipments").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].trackingId").value(trackingId));

        mockMvc.perform(get("/api/admin/shipments")
                        .session(session)
                        .param("search", "apex")
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/admin/shipments")
                        .session(session)
                        .param("search", trackingId.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/admin/shipments")
                        .session(session)
                        .param("status", "DELIVERED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // 13. Dashboard reflects real DB stats
        mockMvc.perform(get("/api/admin/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalShipments").value(1))
                .andExpect(jsonPath("$.cancelledShipments").value(1));

        // 13. Logout invalidates session
        mockMvc.perform(post("/api/auth/logout")
                        .session(session)
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }
}
