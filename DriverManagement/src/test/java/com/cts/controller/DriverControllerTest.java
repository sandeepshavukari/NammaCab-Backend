package com.cts.controller;

import com.cts.dto.DriverRequest;
import com.cts.dto.DriverResponse;
import com.cts.entity.DriverStatus;
import com.cts.entity.Vehicle;
import com.cts.service.DriverService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DriverControllerTest {

    @Mock
    private DriverService driverService;

    @InjectMocks
    private DriverController driverController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private DriverRequest driverRequest;
    private DriverResponse driverResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(driverController).build();
        objectMapper = new ObjectMapper();

        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleNumber("DL01AB1234");
        vehicle.setModel("Toyota Innova");
        vehicle.setType("Sedan");

        driverRequest = new DriverRequest();
        driverRequest.setLicenseNumber("DL1234567890");
        driverRequest.setVehicle(vehicle);

        driverResponse = new DriverResponse();
        driverResponse.setDriverId(1L);
        driverResponse.setAuthUserId(100L);
        driverResponse.setName("John Driver");
        driverResponse.setEmail("driver@email.com");
        driverResponse.setPhone("9876543210");
        driverResponse.setLicenseNumber("DL1234567890");
        driverResponse.setVehicle(vehicle);
        driverResponse.setStatus(DriverStatus.OFFLINE);
    }

    // ==================== CREATE PROFILE TESTS ====================

    @Test
    void createProfile_InvalidRequest() throws Exception {
        DriverRequest invalidRequest = new DriverRequest();
        // Missing required fields

        mockMvc.perform(post("/api/drivers/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(driverService, never()).createDriverProfile(any(DriverRequest.class), any());
    }

    // ==================== GET MY PROFILE TESTS ====================

    @Test
    void getMyProfile_Success() throws Exception {
        when(driverService.getMyProfile(100L))
                .thenReturn(driverResponse);

        mockMvc.perform(get("/api/drivers/profile")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driverId").value(1))
                .andExpect(jsonPath("$.name").value("John Driver"));

        verify(driverService, times(1)).getMyProfile(100L);
    }

    // ==================== GET DRIVER BY ID TESTS ====================

    @Test
    void getDriverById_Success() throws Exception {
        when(driverService.getDriverById(1L))
                .thenReturn(driverResponse);

        mockMvc.perform(get("/api/drivers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driverId").value(1))
                .andExpect(jsonPath("$.name").value("John Driver"));

        verify(driverService, times(1)).getDriverById(1L);
    }

    // ==================== GET AVAILABLE DRIVERS TESTS ====================

    @Test
    void getAvailableDrivers_Success() throws Exception {
        List<DriverResponse> drivers = List.of(driverResponse);
        when(driverService.getAvailableDrivers())
                .thenReturn(drivers);

        mockMvc.perform(get("/api/drivers/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].driverId").value(1))
                .andExpect(jsonPath("$[0].status").value("OFFLINE"));

        verify(driverService, times(1)).getAvailableDrivers();
    }

    @Test
    void getAvailableDrivers_Empty() throws Exception {
        when(driverService.getAvailableDrivers())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/drivers/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(driverService, times(1)).getAvailableDrivers();
    }

    // ==================== GET ALL DRIVERS TESTS ====================

    @Test
    void getAllDrivers_Success() throws Exception {
        List<DriverResponse> drivers = List.of(driverResponse);
        when(driverService.getAllDrivers())
                .thenReturn(drivers);

        mockMvc.perform(get("/api/drivers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].driverId").value(1));

        verify(driverService, times(1)).getAllDrivers();
    }

    // ==================== UPDATE STATUS TESTS ====================

    @Test
    void updateStatus_Success() throws Exception {
        DriverResponse updatedResponse = new DriverResponse();
        updatedResponse.setDriverId(1L);
        updatedResponse.setAuthUserId(100L);
        updatedResponse.setName("John Driver");
        updatedResponse.setStatus(DriverStatus.AVAILABLE);

        when(driverService.updateStatus(100L, DriverStatus.AVAILABLE))
                .thenReturn(updatedResponse);

        mockMvc.perform(put("/api/drivers/status")
                        .param("status", "AVAILABLE")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        verify(driverService, times(1)).updateStatus(100L, DriverStatus.AVAILABLE);
    }

    @Test
    void updateStatus_ToOffline() throws Exception {
        DriverResponse offlineResponse = new DriverResponse();
        offlineResponse.setDriverId(1L);
        offlineResponse.setStatus(DriverStatus.OFFLINE);

        when(driverService.updateStatus(100L, DriverStatus.OFFLINE))
                .thenReturn(offlineResponse);

        mockMvc.perform(put("/api/drivers/status")
                        .param("status", "OFFLINE")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFLINE"));

        verify(driverService, times(1)).updateStatus(100L, DriverStatus.OFFLINE);
    }
}

