package com.cts.service;

import com.cts.client.RideClient;
import com.cts.client.UserClient;
import com.cts.dto.RatingRequest;
import com.cts.dto.RatingResponse;
import com.cts.dto.RideResponse;
import com.cts.dto.UserResponse;
import com.cts.entity.Rating;
import com.cts.repository.RatingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingRepository ratingRepository;

    @Mock
    private RideClient rideClient;

    @Mock
    private UserClient userClient;

    @InjectMocks
    private RatingService ratingService;

    // Field declarations for test data
    private Rating mockRating;
    private RatingRequest ratingRequest;
    private RideResponse mockRideResponse;
    private UserResponse mockCustomerResponse;
    private UserResponse mockDriverResponse;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();

        mockRating = new Rating();
        mockRating.setRatingId(1L);
        mockRating.setRideId(101L);
        mockRating.setCustomerId(100L);
        mockRating.setDriverId(200L);
        mockRating.setStars(5);
        mockRating.setFeedback("Great driver, very professional");
        mockRating.setCreatedAt(now);

        ratingRequest = new RatingRequest();
        ratingRequest.setRideId(101L);
        ratingRequest.setDriverId(200L);
        ratingRequest.setStars(5);
        ratingRequest.setFeedback("Great driver, very professional");

        mockRideResponse = new RideResponse();
        mockRideResponse.setRideId(101L);
        mockRideResponse.setUserId(100L);
        mockRideResponse.setDriverId(200L);
        mockRideResponse.setStatus("COMPLETED");

        mockCustomerResponse = new UserResponse();
        mockCustomerResponse.setUserId(100L);
        mockCustomerResponse.setName("Customer User");
        mockCustomerResponse.setEmail("customer@email.com");
        mockCustomerResponse.setPhone("9876543210");
        mockCustomerResponse.setRole("CUSTOMER");

        mockDriverResponse = new UserResponse();
        mockDriverResponse.setUserId(200L);
        mockDriverResponse.setName("Driver User");
        mockDriverResponse.setEmail("driver@email.com");
        mockDriverResponse.setPhone("9876543211");
        mockDriverResponse.setRole("DRIVER");
    }

    // ==================== GIVE RATING TESTS ====================

    @Test
    void giveRating_Success() {
        when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                .thenReturn(false);
        when(rideClient.getRideById(101L, "100", "CUSTOMER"))
                .thenReturn(mockRideResponse);
        when(ratingRepository.save(any(Rating.class)))
                .thenReturn(mockRating);
        when(userClient.getUserById(100L))
                .thenReturn(mockCustomerResponse);
        when(userClient.getUserById(200L))
                .thenReturn(mockDriverResponse);

        RatingResponse response = ratingService.giveRating(ratingRequest, 100L);

        assertNotNull(response);
        assertEquals(1L, response.getRatingId());
        assertEquals(101L, response.getRideId());
        assertEquals(5, response.getStars());
        assertEquals("Great driver, very professional", response.getFeedback());
        verify(ratingRepository, times(1)).save(any(Rating.class));
    }

    @Test
    void giveRating_AlreadyRated_ThrowsException() {
        when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                .thenReturn(true);

        assertThrows(RuntimeException.class,
                () -> ratingService.giveRating(ratingRequest, 100L));

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void giveRating_RideNotCompleted_ThrowsException() {
        mockRideResponse.setStatus("IN_PROGRESS");

        when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                .thenReturn(false);
        when(rideClient.getRideById(101L, "100", "CUSTOMER"))
                .thenReturn(mockRideResponse);

        assertThrows(RuntimeException.class,
                () -> ratingService.giveRating(ratingRequest, 100L));

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void giveRating_NotYourRide_ThrowsException() {
        mockRideResponse.setUserId(999L);

        when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                .thenReturn(false);
        when(rideClient.getRideById(101L, "100", "CUSTOMER"))
                .thenReturn(mockRideResponse);

        assertThrows(RuntimeException.class,
                () -> ratingService.giveRating(ratingRequest, 100L));

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void giveRating_WithDifferentStarRatings() {
        for (int stars = 1; stars <= 5; stars++) {
            ratingRequest.setStars(stars);

            Rating ratingWithStars = new Rating();
            ratingWithStars.setRatingId((long) stars);
            ratingWithStars.setRideId(101L);
            ratingWithStars.setCustomerId(100L);
            ratingWithStars.setDriverId(200L);
            ratingWithStars.setStars(stars);
            ratingWithStars.setFeedback("Feedback");

            when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                    .thenReturn(false);
            when(rideClient.getRideById(101L, "100", "CUSTOMER"))
                    .thenReturn(mockRideResponse);
            when(ratingRepository.save(any(Rating.class)))
                    .thenReturn(ratingWithStars);
            when(userClient.getUserById(100L))
                    .thenReturn(mockCustomerResponse);
            when(userClient.getUserById(200L))
                    .thenReturn(mockDriverResponse);

            RatingResponse response = ratingService.giveRating(ratingRequest, 100L);
            assertEquals(stars, response.getStars());
        }
    }

    // ==================== GET DRIVER RATINGS TESTS ====================

    @Test
    void getDriverRatings_Success() {
        Rating rating1 = mockRating;

        Rating rating2 = new Rating();
        rating2.setRatingId(2L);
        rating2.setRideId(102L);
        rating2.setCustomerId(101L);
        rating2.setDriverId(200L);
        rating2.setStars(4);
        rating2.setFeedback("Good service");

        List<Rating> ratingList = List.of(rating1, rating2);

        when(ratingRepository.findByDriverId(200L)).thenReturn(ratingList);
        when(userClient.getUserById(100L)).thenReturn(mockCustomerResponse);
        when(userClient.getUserById(200L)).thenReturn(mockDriverResponse);
        when(userClient.getUserById(101L)).thenReturn(mockCustomerResponse);

        List<RatingResponse> responses = ratingService.getDriverRatings(200L);

        assertNotNull(responses);
        assertEquals(2, responses.size());
        verify(ratingRepository, times(1)).findByDriverId(200L);
    }

    @Test
    void getDriverRatings_Empty_ReturnsEmptyList() {
        when(ratingRepository.findByDriverId(200L)).thenReturn(List.of());

        List<RatingResponse> responses = ratingService.getDriverRatings(200L);

        assertNotNull(responses);
        assertEquals(0, responses.size());
    }

    // ==================== GET DRIVER AVERAGE RATING TESTS ====================

    @Test
    void getDriverAverageRating_Success() {
        when(ratingRepository.findAverageStarsByDriverId(200L))
                .thenReturn(4.5);

        Double averageRating = ratingService.getDriverAverageRating(200L);

        assertNotNull(averageRating);
        assertEquals(4.5, averageRating);
    }

    @Test
    void getDriverAverageRating_NoRatings_ReturnsZero() {
        when(ratingRepository.findAverageStarsByDriverId(200L))
                .thenReturn(null);

        Double averageRating = ratingService.getDriverAverageRating(200L);

        assertNotNull(averageRating);
        assertEquals(0.0, averageRating);
    }

    @Test
    void getDriverAverageRating_RoundsToOneDecimalPlace() {
        when(ratingRepository.findAverageStarsByDriverId(200L))
                .thenReturn(4.56);

        Double averageRating = ratingService.getDriverAverageRating(200L);

        assertEquals(4.6, averageRating);
    }

    @Test
    void getDriverAverageRating_WithVariousAverages() {
        Double[] testAverages = {1.0, 2.5, 3.7, 4.3, 5.0};

        for (Double avg : testAverages) {
            when(ratingRepository.findAverageStarsByDriverId(200L))
                    .thenReturn(avg);

            Double result = ratingService.getDriverAverageRating(200L);

            assertNotNull(result);
            assertTrue(result >= 0 && result <= 5.0);
        }
    }

    // ==================== GET MY RATINGS TESTS ====================

    @Test
    void getMyRatings_Success() {
        List<Rating> ratingList = List.of(mockRating);

        when(ratingRepository.findByCustomerId(100L)).thenReturn(ratingList);
        when(userClient.getUserById(100L)).thenReturn(mockCustomerResponse);
        when(userClient.getUserById(200L)).thenReturn(mockDriverResponse);

        List<RatingResponse> responses = ratingService.getMyRatings(100L);

        assertNotNull(responses);
        assertEquals(1, responses.size());
        verify(ratingRepository, times(1)).findByCustomerId(100L);
    }

    @Test
    void getMyRatings_Empty_ReturnsEmptyList() {
        when(ratingRepository.findByCustomerId(100L)).thenReturn(List.of());

        List<RatingResponse> responses = ratingService.getMyRatings(100L);

        assertNotNull(responses);
        assertEquals(0, responses.size());
    }

    @Test
    void getMyRatings_MultipleRatings_Success() {
        Rating rating1 = mockRating;

        Rating rating2 = new Rating();
        rating2.setRatingId(2L);
        rating2.setRideId(102L);
        rating2.setCustomerId(100L);
        rating2.setDriverId(201L);
        rating2.setStars(3);
        rating2.setFeedback("Average service");

        List<Rating> ratingList = List.of(rating1, rating2);

        when(ratingRepository.findByCustomerId(100L)).thenReturn(ratingList);
        when(userClient.getUserById(100L)).thenReturn(mockCustomerResponse);
        when(userClient.getUserById(200L)).thenReturn(mockDriverResponse);
        when(userClient.getUserById(201L)).thenReturn(mockDriverResponse);

        List<RatingResponse> responses = ratingService.getMyRatings(100L);

        assertNotNull(responses);
        assertEquals(2, responses.size());
    }

    // ==================== INTEGRATION TESTS ====================

    @Test
    void giveRating_IntegrationWithFeignClients() {
        when(ratingRepository.existsByRideIdAndCustomerId(101L, 100L))
                .thenReturn(false);
        when(rideClient.getRideById(101L, "100", "CUSTOMER"))
                .thenReturn(mockRideResponse);
        when(ratingRepository.save(any(Rating.class)))
                .thenReturn(mockRating);
        when(userClient.getUserById(100L))
                .thenReturn(mockCustomerResponse);
        when(userClient.getUserById(200L))
                .thenReturn(mockDriverResponse);

        RatingResponse response = ratingService.giveRating(ratingRequest, 100L);

        assertNotNull(response);
        assertEquals("Customer User", response.getCustomerName());
        assertEquals("Driver User", response.getDriverName());
        verify(rideClient, times(1)).getRideById(101L, "100", "CUSTOMER");
        verify(userClient, times(2)).getUserById(any());
    }
}

