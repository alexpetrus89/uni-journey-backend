package com.alex.unijourneybackend.infrastructure.web.clienterrors;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * An error seen in a user's browser. Sizes are capped: the endpoint is public and its content ends
 * up in the logs.
 *
 * @param kind     {@code error} (uncaught exception) or {@code http} (a failed API call)
 * @param url      the page (path only: the frontend strips query and fragment)
 * @param status   HTTP status of a failed API call, 0 when the server wasn't reached
 * @param traceId  the backend trace id of the failed call, when the response carried one
 */
public record ClientErrorReport(
    @NotBlank @Pattern(regexp = "error|http") String kind,
    @NotBlank @Size(max = 500) String message,
    @Size(max = 4000) String stack,
    @Size(max = 300) String url,
    @Min(0) @Max(599) Integer status,
    @Size(max = 64) String traceId,
    @Size(max = 64) String appVersion
) {}
