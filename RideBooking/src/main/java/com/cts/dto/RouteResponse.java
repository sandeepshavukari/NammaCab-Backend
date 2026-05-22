package com.cts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for OSRM routing response.
 * OSRM API returns distance in meters and duration in seconds.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RouteResponse {
    private String code; // "Ok" for successful response
    private List<Route> routes;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Route {
        private Double distance; // in meters
        private Double duration; // in seconds
        private String geometry;
    }
}

