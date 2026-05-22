package com.cts.controller;

import com.cts.dto.RatingRequest;
import com.cts.dto.RatingResponse;
import com.cts.service.RatingService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class RatingControllerTest {

    @Mock
    private RatingService ratingService;

    @InjectMocks
    private RatingController ratingController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    // Field declarations for test data
    private RatingRequest ratingRequest;
    private RatingResponse ratingResponse;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(ratingController).build();
        objectMapper = new ObjectMapper();

        LocalDateTime now = LocalDateTime.now();

        ratingRequest = new RatingRequest();
        ratingRequest.setRideId(101L);
        ratingRequest.setDriverId(200L);
        ratingRequest.setStars(5);
        ratingRequest.setFeedback("Great driver, very professional");

        ratingResponse = new RatingResponse();
        ratingResponse.setRatingId(1L);
        ratingResponse.setRideId(101L);
        ratingResponse.setCustomerName("Customer User");
        ratingResponse.setDriverName("Driver User");
        ratingResponse.setStars(5);
        ratingResponse.setFeedback("Great driver, very professional");
        ratingResponse.setCreatedAt(now);
    }

    // ==================== GIVE RATING TESTS ====================

    @Test
    void giveRating_Success() throws Exception {
        when(ratingService.giveRating(any(RatingRequest.class), eq(100L)))
                .thenReturn(ratingResponse);

        mockMvc.perform(post("/api/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(ratingRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ratingId").value(1))
                .andExpect(jsonPath("$.stars").value(5))
                .andExpect(jsonPath("$.feedback").value("Great driver, very professional"));

        verify(ratingService, times(1)).giveRating(any(RatingRequest.class), eq(100L));
    }

    @Test
    void giveRating_InvalidRequest_MissingStars() throws Exception {
        RatingRequest invalidRequest = new RatingRequest();
        invalidRequest.setRideId(101L);
        invalidRequest.setDriverId(200L);
        invalidRequest.setFeedback("Good service");
        // Missing stars

        mockMvc.perform(post("/api/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(ratingService, never()).giveRating(any(RatingRequest.class), any());
    }

    @Test
    void giveRating_InvalidRequest_MissingRideId() throws Exception {
        RatingRequest invalidRequest = new RatingRequest();
        invalidRequest.setDriverId(200L);
        invalidRequest.setStars(5);
        invalidRequest.setFeedback("Good service");
        // Missing rideId

        mockMvc.perform(post("/api/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(ratingService, never()).giveRating(any(RatingRequest.class), any());
    }

    @Test
    void giveRating_With1Star() throws Exception {
        RatingRequest oneStarRequest = new RatingRequest();
        oneStarRequest.setRideId(101L);
        oneStarRequest.setDriverId(200L);
        oneStarRequest.setStars(1);
        oneStarRequest.setFeedback("Poor service");

        RatingResponse oneStarResponse = new RatingResponse();
        oneStarResponse.setRatingId(2L);
        oneStarResponse.setStars(1);
        oneStarResponse.setFeedback("Poor service");

        when(ratingService.giveRating(any(RatingRequest.class), eq(100L)))
                .thenReturn(oneStarResponse);

        mockMvc.perform(post("/api/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(oneStarRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stars").value(1));

        verify(ratingService, times(1)).giveRating(any(RatingRequest.class), eq(100L));
    }

    @Test
    void giveRating_With3Stars() throws Exception {
        RatingRequest threeStarRequest = new RatingRequest();
        threeStarRequest.setRideId(101L);
        threeStarRequest.setDriverId(200L);
        threeStarRequest.setStars(3);
        threeStarRequest.setFeedback("Average service");

        RatingResponse threeStarResponse = new RatingResponse();
        threeStarResponse.setRatingId(3L);
        threeStarResponse.setStars(3);
        threeStarResponse.setFeedback("Average service");

        when(ratingService.giveRating(any(RatingRequest.class), eq(100L)))
                .thenReturn(threeStarResponse);

        mockMvc.perform(post("/api/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "100")
                        .content(objectMapper.writeValueAsString(threeStarRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stars").value(3));

        verify(ratingService, times(1)).giveRating(any(RatingRequest.class), eq(100L));
    }

    // ==================== GET DRIVER RATINGS TESTS ====================

    @Test
    void getDriverRatings_Success() throws Exception {
        List<RatingResponse> ratings = List.of(ratingResponse);

        when(ratingService.getDriverRatings(200L))
                .thenReturn(ratings);

        mockMvc.perform(get("/api/ratings/driver/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].driverId").doesNotExist()) // No driverId in response
                .andExpect(jsonPath("$[0].stars").value(5))
                .andExpect(jsonPath("$.length()").value(1));

        verify(ratingService, times(1)).getDriverRatings(200L);
    }

    @Test
    void getDriverRatings_MultipleRatings() throws Exception {
        RatingResponse rating2 = new RatingResponse();
        rating2.setRatingId(2L);
        rating2.setStars(4);
        rating2.setFeedback("Good service");

        List<RatingResponse> ratings = List.of(ratingResponse, rating2);

        when(ratingService.getDriverRatings(200L))
                .thenReturn(ratings);

        mockMvc.perform(get("/api/ratings/driver/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].stars").value(5))
                .andExpect(jsonPath("$[1].stars").value(4));

        verify(ratingService, times(1)).getDriverRatings(200L);
    }

    @Test
    void getDriverRatings_Empty() throws Exception {
        when(ratingService.getDriverRatings(200L))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/ratings/driver/200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(ratingService, times(1)).getDriverRatings(200L);
    }

    // ==================== GET DRIVER AVERAGE RATING TESTS ====================

    @Test
    void getDriverAverageRating_Success() throws Exception {
        when(ratingService.getDriverAverageRating(200L))
                .thenReturn(4.5);

        mockMvc.perform(get("/api/ratings/driver/200/average"))
                .andExpect(status().isOk())
                .andExpect(content().string("4.5"));

        verify(ratingService, times(1)).getDriverAverageRating(200L);
    }

    @Test
    void getDriverAverageRating_FullStars() throws Exception {
        when(ratingService.getDriverAverageRating(200L))
                .thenReturn(5.0);

        mockMvc.perform(get("/api/ratings/driver/200/average"))
                .andExpect(status().isOk())
                .andExpect(content().string("5.0"));

        verify(ratingService, times(1)).getDriverAverageRating(200L);
    }

    @Test
    void getDriverAverageRating_NoRatings() throws Exception {
        when(ratingService.getDriverAverageRating(200L))
                .thenReturn(0.0);

        mockMvc.perform(get("/api/ratings/driver/200/average"))
                .andExpect(status().isOk())
                .andExpect(content().string("0.0"));

        verify(ratingService, times(1)).getDriverAverageRating(200L);
    }

    @Test
    void getDriverAverageRating_LowRating() throws Exception {
        when(ratingService.getDriverAverageRating(200L))
                .thenReturn(2.3);

        mockMvc.perform(get("/api/ratings/driver/200/average"))
                .andExpect(status().isOk())
                .andExpect(content().string("2.3"));

        verify(ratingService, times(1)).getDriverAverageRating(200L);
    }

    // ==================== GET MY RATINGS TESTS ====================

    @Test
    void getMyRatings_Success() throws Exception {
        List<RatingResponse> ratings = List.of(ratingResponse);

        when(ratingService.getMyRatings(100L))
                .thenReturn(ratings);

        mockMvc.perform(get("/api/ratings/my")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ratingId").value(1))
                .andExpect(jsonPath("$[0].stars").value(5))
                .andExpect(jsonPath("$.length()").value(1));

        verify(ratingService, times(1)).getMyRatings(100L);
    }

    @Test
    void getMyRatings_MultipleRatings() throws Exception {
        RatingResponse rating2 = new RatingResponse();
        rating2.setRatingId(2L);
        rating2.setStars(4);
        rating2.setFeedback("Good service");

        RatingResponse rating3 = new RatingResponse();
        rating3.setRatingId(3L);
        rating3.setStars(3);
        rating3.setFeedback("Average service");

        List<RatingResponse> ratings = List.of(ratingResponse, rating2, rating3);

        when(ratingService.getMyRatings(100L))
                .thenReturn(ratings);

        mockMvc.perform(get("/api/ratings/my")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].stars").value(5))
                .andExpect(jsonPath("$[1].stars").value(4))
                .andExpect(jsonPath("$[2].stars").value(3));

        verify(ratingService, times(1)).getMyRatings(100L);
    }

    @Test
    void getMyRatings_Empty() throws Exception {
        when(ratingService.getMyRatings(100L))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/ratings/my")
                        .header("X-User-Id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(ratingService, times(1)).getMyRatings(100L);
    }
}

