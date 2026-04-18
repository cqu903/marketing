package com.company.acquisition.api;

import com.company.acquisition.config.AcquisitionProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthReturnsOkStatus() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\"}"));
    }

    @Test
    void acquisitionPropertiesExposeDatabaseCredentials() {
        AcquisitionProperties properties = new AcquisitionProperties();
        properties.setDatabaseUrl("jdbc:mysql://localhost:3306/acquisition");
        properties.setDatabaseUsername("root");
        properties.setDatabasePassword("root");

        org.junit.jupiter.api.Assertions.assertEquals(
                "jdbc:mysql://localhost:3306/acquisition",
                properties.getDatabaseUrl()
        );
        org.junit.jupiter.api.Assertions.assertEquals("root", properties.getDatabaseUsername());
        org.junit.jupiter.api.Assertions.assertEquals("root", properties.getDatabasePassword());
    }
}
